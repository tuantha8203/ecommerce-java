package io.github.tuantha8203.ecommerce.app.order.application;

import io.github.tuantha8203.ecommerce.app.order.application.port.in.ChangeOrderStatusUseCase;
import io.github.tuantha8203.ecommerce.app.order.application.port.in.ReleaseExpiredOrdersUseCase;
import io.github.tuantha8203.ecommerce.app.order.application.port.out.OrderExpiryStore;
import io.github.tuantha8203.ecommerce.app.order.domain.IllegalOrderStatusTransitionException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.stereotype.Service;

/**
 * KHÔNG @Transactional: mỗi đơn huỷ trong transaction RIÊNG (qua cancel() của ChangeOrderStatusUseCase).
 * Một đơn lỗi chỉ rollback đơn đó, không kéo cả lô; đơn đã huỷ xong thì đã commit, job chết giữa chừng cũng không mất.
 * Tái dùng cancel(): nhả hàng, đổi trạng thái có @Version, phát OrderCancelled (email) y như khách tự huỷ.
 * <p>
 * Ba loại kết quả xấu, ba cách xử lý:
 * - đến sau (đơn vừa đổi trạng thái, xung đột version/khoá): bỏ qua, không phải lỗi;
 * - lỗi tạm thời của database: bỏ qua, lượt sau thử lại;
 * - lỗi còn lại (dữ liệu lệch…): thử lại cũng vô ích → ĐÁNH DẤU để các lượt sau bỏ qua (đơn "độc", poison).
 */
@Service
class ExpiredOrderReleaser implements ReleaseExpiredOrdersUseCase {

    private static final Logger log = LoggerFactory.getLogger(ExpiredOrderReleaser.class);

    private final OrderExpiryStore expiryStore;
    private final ChangeOrderStatusUseCase lifecycle;
    private final Clock clock;
    private final Duration holdFor;
    private final int batchSize;

    ExpiredOrderReleaser(
            OrderExpiryStore expiryStore,
            ChangeOrderStatusUseCase lifecycle,
            Clock clock,
            @Value("${orders.expiry.hold-for:15m}") Duration holdFor,
            @Value("${orders.expiry.batch-size:100}") int batchSize) {
        this.expiryStore = expiryStore;
        this.lifecycle = lifecycle;
        this.clock = clock;
        this.holdFor = holdFor;
        this.batchSize = batchSize;
    }

    @Override
    public ReleaseResult releaseExpired() {
        Instant cutoff = clock.instant().minus(holdFor);
        List<Long> ids = expiryStore.findExpirable(cutoff, batchSize);
        int cancelled = 0;
        int skipped = 0;
        int failed = 0;
        for (Long id : ids) {
            try {
                lifecycle.cancel(id);
                cancelled++;
                log.info("Huỷ đơn #{}: giữ hàng quá {} mà chưa thanh toán", id, holdFor);
            } catch (IllegalOrderStatusTransitionException
                    | CheckoutInProgressException
                    | ConcurrencyFailureException e) {
                skipped++;
                log.info(
                        "Bỏ qua đơn #{}: vừa được xử lý ở nơi khác ({})",
                        id,
                        e.getClass().getSimpleName());
            } catch (TransientDataAccessException e) {
                // ConcurrencyFailureException cũng là Transient… nhưng đã bắt ở trên (catch con trước, cha sau)
                skipped++;
                log.warn(
                        "Lỗi tạm thời khi huỷ đơn #{} ({}), thử lại lượt sau",
                        id,
                        e.getClass().getSimpleName());
            } catch (RuntimeException e) {
                failed++;
                log.error(
                        "Không huỷ được đơn #{}: {}. Đánh dấu để các lượt sau bỏ qua, cần người xử lý",
                        id,
                        e.getMessage(),
                        e);
                markFailed(id, e);
            }
        }
        return new ReleaseResult(ids.size(), cancelled, skipped, failed);
    }

    /**
     * Đánh dấu hỏng (ví dụ database sập luôn) thì thôi: đơn còn PENDING, lượt sau gặp lại và thử đánh dấu lần nữa.
     */
    private void markFailed(Long id, RuntimeException cause) {
        try {
            expiryStore.markExpiryFailed(id, cause.getMessage(), clock.instant());
        } catch (RuntimeException e) {
            log.warn("Không đánh dấu được đơn #{}: {}", id, e.getMessage());
        }
    }
}
