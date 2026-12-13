package io.github.tuantha8203.ecommerce.app.order.application.port.in;

/**
 * Port vào (P47): trả lời của các bên tham gia saga (adapter Kafka gọi vào đây).
 * Mọi phương thức idempotent: trả lời đến trùng hoặc đến khi saga đã qua bước đó thì bỏ qua.
 */
public interface CheckoutSagaUseCase {

    /** Inventory đã giữ đủ hàng cho đơn. */
    void stockReserved(Long orderId);

    /** Inventory không giữ được hàng (thiếu hàng…): huỷ đơn. Không có gì phải nhả vì chưa giữ được gì. */
    void stockRejected(Long orderId, String reason);

    /** Compensation xong: inventory đã nhả hàng của đơn thanh toán thất bại → huỷ đơn. */
    void stockReleased(Long orderId);
}
