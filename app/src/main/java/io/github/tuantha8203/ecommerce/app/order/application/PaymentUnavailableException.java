package io.github.tuantha8203.ecommerce.app.order.application;

import java.time.Duration;

/**
 * P48: không thanh toán được vì cổng thanh toán có sự cố (không phải thẻ bị từ chối) → 503 + Retry-After.
 * Transaction của payOrder rollback: không có lần thanh toán nào được lưu, đơn và saga giữ nguyên để thử lại.
 */
public class PaymentUnavailableException extends RuntimeException {

    private final Duration retryAfter;

    public PaymentUnavailableException(String message, Duration retryAfter, Throwable cause) {
        super(message, cause);
        this.retryAfter = retryAfter;
    }

    public Duration retryAfter() {
        return retryAfter;
    }
}
