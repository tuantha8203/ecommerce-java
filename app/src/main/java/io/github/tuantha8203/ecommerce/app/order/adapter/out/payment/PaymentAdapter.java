package io.github.tuantha8203.ecommerce.app.order.adapter.out.payment;

import io.github.resilience4j.bulkhead.Bulkhead;
import io.github.resilience4j.bulkhead.BulkheadFullException;
import io.github.resilience4j.bulkhead.BulkheadRegistry;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryRegistry;
import io.github.tuantha8203.ecommerce.app.order.application.InvalidPaymentMethodException;
import io.github.tuantha8203.ecommerce.app.order.application.PaymentUnavailableException;
import io.github.tuantha8203.ecommerce.app.order.application.port.out.PaymentGateway;
import io.github.tuantha8203.ecommerce.app.order.domain.Money;
import io.github.tuantha8203.ecommerce.app.payment.PaymentGatewayException;
import io.github.tuantha8203.ecommerce.app.payment.PaymentReceipt;
import io.github.tuantha8203.ecommerce.app.payment.PaymentRequest;
import io.github.tuantha8203.ecommerce.app.payment.PaymentStatus;
import io.github.tuantha8203.ecommerce.app.payment.Payments;
import io.github.tuantha8203.ecommerce.app.payment.UnsupportedPaymentMethodException;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Cài đặt port PaymentGateway bằng API của module payment: đổi Money ↔ số + mã tiền tệ, dịch lỗi.
 * P48: lời gọi đi qua circuit breaker "payment" (cấu hình trong application.yaml). Cùng thread → vẫn trong
 * transaction của payOrder (P47 cần điều đó).
 */
@Component
class PaymentAdapter implements PaymentGateway {

    static final String RESILIENCE_NAME = "payment";

    private static final Logger log = LoggerFactory.getLogger(PaymentAdapter.class);

    /** Gợi ý client thử lại sau bao lâu khi cổng có sự cố (chưa mở circuit). */
    private static final Duration RETRY_AFTER = Duration.ofSeconds(5);

    private final Payments payments;
    private final CircuitBreaker circuitBreaker;
    private final Retry retry;
    private final Bulkhead bulkhead;

    PaymentAdapter(
            Payments payments,
            CircuitBreakerRegistry circuitBreakers,
            RetryRegistry retries,
            BulkheadRegistry bulkheads) {
        this.payments = payments;
        this.circuitBreaker = circuitBreakers.circuitBreaker(RESILIENCE_NAME);
        this.retry = retries.retry(RESILIENCE_NAME);
        this.circuitBreaker
                .getEventPublisher()
                .onStateTransition(
                        event -> log.warn("Circuit breaker '{}': {}", RESILIENCE_NAME, event.getStateTransition()));
        this.retry
                .getEventPublisher()
                .onRetry(event -> log.warn(
                        "Retry '{}': thử lại lần {} sau {} ms ({})",
                        RESILIENCE_NAME,
                        event.getNumberOfRetryAttempts(),
                        event.getWaitInterval().toMillis(),
                        event.getLastThrowable().getMessage()));
        this.bulkhead = bulkheads.bulkhead(RESILIENCE_NAME);
    }

    @Override
    public PaymentOutcome pay(Long orderId, Money amount, String method, String paymentToken) {
        PaymentRequest request =
                new PaymentRequest(orderId, amount.amount(), amount.currency().getCurrencyCode(), method, paymentToken);
        try {
            // Bulkhead ngoài cùng: quá số lời gọi đồng thời → từ chối ngay, không tới retry/circuit.
            // Retry bao circuit breaker: mỗi lần thử đều được circuit đếm; circuit mở giữa chừng → dừng thử.
            PaymentReceipt receipt = Bulkhead.decorateSupplier(
                            bulkhead,
                            Retry.decorateSupplier(
                                    retry,
                                    CircuitBreaker.decorateSupplier(circuitBreaker, () -> payments.pay(request))))
                    .get();
            return new PaymentOutcome(
                    receipt.paymentId(),
                    receipt.method(),
                    receipt.status().name(),
                    receipt.status() != PaymentStatus.DECLINED,
                    receipt.message());
        } catch (UnsupportedPaymentMethodException e) {
            throw new InvalidPaymentMethodException(e.getMessage());
        } catch (CallNotPermittedException e) {
            // Circuit đang mở: KHÔNG gọi cổng, trả lỗi ngay. Thử lại sau khi hết thời gian mở.
            throw new PaymentUnavailableException(
                    "Cổng thanh toán đang lỗi liên tục, tạm ngừng gọi (circuit breaker mở)", retryAfterOpen(), e);
        } catch (BulkheadFullException e) {
            throw new PaymentUnavailableException(
                    "Quá nhiều thanh toán đang chờ cổng thanh toán, thử lại sau", RETRY_AFTER, e);
        } catch (PaymentGatewayException e) {
            throw new PaymentUnavailableException(e.getMessage(), RETRY_AFTER, e);
        }
    }

    private Duration retryAfterOpen() {
        long millis = circuitBreaker
                .getCircuitBreakerConfig()
                .getWaitIntervalFunctionInOpenState()
                .apply(1);
        return Duration.ofMillis(millis);
    }
}
