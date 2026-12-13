package io.github.tuantha8203.ecommerce.app.payment;

/**
 * P48: cổng thanh toán không trả lời được – lỗi HẠ TẦNG, khác "bị từ chối" (kết quả nghiệp vụ, trả biên lai DECLINED).
 * Không có biên lai nào được lưu; người gọi có thể thử lại sau.
 */
public class PaymentGatewayException extends RuntimeException {

    public PaymentGatewayException(String message) {
        super(message);
    }
}
