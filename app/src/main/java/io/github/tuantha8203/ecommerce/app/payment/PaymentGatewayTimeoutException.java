package io.github.tuantha8203.ecommerce.app.payment;

/**
 * P48: cổng không trả lời trong thời gian chờ của client. KHÔNG biết đã trừ tiền hay chưa → KHÔNG được tự thử lại;
 * cần đối soát với cổng (theo orderId) trước khi cho thanh toán lại.
 */
public class PaymentGatewayTimeoutException extends PaymentGatewayException {

    public PaymentGatewayTimeoutException(String message) {
        super(message);
    }
}
