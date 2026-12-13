package io.github.tuantha8203.ecommerce.app.payment;

/** P48: không kết nối được cổng – lỗi xảy ra TRƯỚC khi trừ tiền, nên thử lại an toàn. */
public class PaymentGatewayUnavailableException extends PaymentGatewayException {

    public PaymentGatewayUnavailableException(String message) {
        super(message);
    }
}
