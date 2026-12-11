package io.github.tuantha8203.ecommerce.app.shipping;

import jakarta.annotation.PreDestroy;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Hỏi phí từ mọi hãng.
 * - sequential: lần lượt từng hãng → tổng thời gian = TỔNG độ trễ.
 * - parallel:   mỗi hãng một virtual thread → tổng thời gian ≈ hãng chậm nhất, nhưng không quá timeout.
 * <p>
 * Executor KHÔNG khai báo thành bean: Spring Boot thấy có bean Executor sẽ bỏ applicationTaskExecutor mặc định của nó.
 */
@Service
class ShippingQuoteService {

    private static final Logger log = LoggerFactory.getLogger(ShippingQuoteService.class);

    private final List<Carrier> carriers;
    private final Duration timeout;
    /**
     * Một virtual thread mới cho MỖI tác vụ (không cần pool: virtual thread rẻ). Đặt tên để thấy trong log.
     */
    private final ExecutorService executor = Executors.newThreadPerTaskExecutor(
            Thread.ofVirtual().name("shipping-", 0).factory());

    ShippingQuoteService(List<Carrier> carriers, @Value("${shipping.quote-timeout:500ms}") Duration timeout) {
        this.carriers = carriers;
        this.timeout = timeout;
    }

    QuoteResult quote(ShipmentRequest request, QuoteMode mode) {
        return switch (mode) {
            case SEQUENTIAL -> sequential(request);
            case PARALLEL -> parallel(request);
        };
    }

    QuoteResult sequential(ShipmentRequest request) {
        long start = System.nanoTime();
        List<QuoteOutcome> outcomes =
                carriers.stream().map(carrier -> callSafely(carrier, request)).toList();
        return QuoteResult.of(QuoteMode.SEQUENTIAL, outcomes, millisSince(start));
    }

    /**
     * completeOnTimeout: hết thời gian thì future hoàn tất bằng kết quả TIMEOUT. CHÚ Ý: tác vụ bên dưới VẪN CHẠY tiếp
     * (CompletableFuture không ngắt thread). Với HTTP thật phải đặt thêm timeout ở HTTP client.
     */
    QuoteResult parallel(ShipmentRequest request) {
        long start = System.nanoTime();
        List<CompletableFuture<QuoteOutcome>> futures = carriers.stream()
                .map(carrier -> CompletableFuture.supplyAsync(() -> callSafely(carrier, request), executor)
                        .completeOnTimeout(
                                QuoteOutcome.timeout(carrier.code(), timeout.toMillis()),
                                timeout.toMillis(),
                                TimeUnit.MILLISECONDS))
                .toList();
        List<QuoteOutcome> outcomes =
                futures.stream().map(CompletableFuture::join).toList();
        return QuoteResult.of(QuoteMode.PARALLEL, outcomes, millisSince(start));
    }

    /**
     * Lỗi của MỘT hãng thành kết quả ERROR: không để nó làm hỏng câu trả lời của các hãng khác.
     */
    private static QuoteOutcome callSafely(Carrier carrier, ShipmentRequest request) {
        log.debug("Hỏi {} trên {}", carrier.code(), Thread.currentThread());
        try {
            return QuoteOutcome.ok(carrier.quote(request));
        } catch (RuntimeException e) {
            log.warn("Hãng {} lỗi: {}", carrier.code(), e.getMessage());
            return QuoteOutcome.error(carrier.code(), e.getMessage());
        }
    }

    private static long millisSince(long startNanos) {
        return Duration.ofNanos(System.nanoTime() - startNanos).toMillis();
    }

    /**
     * Khi app tắt: không nhận việc mới, chờ các lời gọi đang dở xong.
     */
    @PreDestroy
    void close() {
        executor.close();
    }
}
