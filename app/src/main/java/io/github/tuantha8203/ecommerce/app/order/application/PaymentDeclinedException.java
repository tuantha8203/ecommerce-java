package io.github.tuantha8203.ecommerce.app.order.application;

/**
 * Cổng thanh toán từ chối. Lần thử vẫn được lưu (noRollbackFor), đơn giữ nguyên PENDING.
 */
public class PaymentDeclinedException extends RuntimeException {

    private final Long paymentId;

    public PaymentDeclinedException(Long paymentId, String reason) {
        super(reason);
        this.paymentId = paymentId;
    }

    public Long paymentId() {
        return paymentId;
    }
}
