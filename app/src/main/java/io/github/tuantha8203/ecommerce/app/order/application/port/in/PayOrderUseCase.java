package io.github.tuantha8203.ecommerce.app.order.application.port.in;

/**
 * Khách thanh toán đơn bằng một phương thức. Thành công → PAID; bị từ chối → PaymentDeclinedException.
 */
public interface PayOrderUseCase {

    PayOrderResult payOrder(PayOrderCommand command);
}
