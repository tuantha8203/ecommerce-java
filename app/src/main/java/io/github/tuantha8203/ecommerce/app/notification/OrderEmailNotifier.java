package io.github.tuantha8203.ecommerce.app.notification;

import io.github.tuantha8203.ecommerce.app.order.event.OrderCancelled;
import io.github.tuantha8203.ecommerce.app.order.event.OrderCreated;
import io.github.tuantha8203.ecommerce.app.order.event.OrderEvent;
import io.github.tuantha8203.ecommerce.app.order.event.OrderPaid;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Gửi email theo sự kiện của đơn hàng.
 *
 * @TransactionalEventListener (mặc định phase = AFTER_COMMIT):
 * - sự kiện phát trong transaction → Spring giữ lại, chỉ gọi listener SAU KHI commit thành công;
 * - transaction rollback → sự kiện bị bỏ, listener không chạy;
 * - phát khi KHÔNG có transaction → mặc định cũng bị bỏ (fallbackExecution = false). Đây là cái bẫy dễ dính nhất.
 * <p>
 * Mọi lỗi được nuốt và log: lúc này đơn ĐÃ commit; để lỗi email lọt ra thì client nhận 500 cho một đơn đã tạo xong.
 * Hạn chế: app chết giữa commit và lúc gửi → mất email. Cách bền hơn: event publication registry / outbox (Phase 5).
 */
@Component
class OrderEmailNotifier {

    private static final Logger log = LoggerFactory.getLogger(OrderEmailNotifier.class);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final NotificationSender sender;
    private final Clock clock;

    OrderEmailNotifier(NotificationSender sender, Clock clock) {
        this.sender = sender;
        this.clock = clock;
    }

    @TransactionalEventListener
    public void onCreated(OrderCreated event) {
        send(
                event,
                "Đơn hàng #%d đã được đặt lúc %s. Tổng thanh toán: %s %s"
                        .formatted(event.orderId(), time(event), event.total().toPlainString(), event.currency()));
    }

    @TransactionalEventListener
    public void onPaid(OrderPaid event) {
        send(
                event,
                "Đơn hàng #%d đã được thanh toán (%s) lúc %s"
                        .formatted(event.orderId(), event.paymentMethod(), time(event)));
    }

    @TransactionalEventListener
    public void onCancelled(OrderCancelled event) {
        send(event, "Đơn hàng #%d đã bị huỷ lúc %s".formatted(event.orderId(), time(event)));
    }

    private void send(OrderEvent event, String message) {
        try {
            sender.send(event.customerEmail(), message);
        } catch (RuntimeException e) {
            log.error(
                    "Không gửi được thông báo {} cho đơn #{}", event.getClass().getSimpleName(), event.orderId(), e);
        }
    }

    /**
     * Thời điểm sự kiện XẢY RA (không phải lúc gửi), theo múi giờ của Clock.
     */
    private String time(OrderEvent event) {
        return LocalDateTime.ofInstant(event.occurredAt(), clock.getZone()).format(TIME);
    }
}
