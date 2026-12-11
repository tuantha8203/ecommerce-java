package io.github.tuantha8203.ecommerce.app.order.application.port.in;

import io.github.tuantha8203.ecommerce.app.order.domain.Order;

/** Port vào: điều ứng dụng làm được, nhìn từ bên ngoài (REST, message, CLI…). */
public interface PlaceOrderUseCase {

    PlaceOrderResult place(PlaceOrderCommand command);

    /** Tiện cho chỗ chỉ cần đơn hàng (test, job). */
    default Order placeOrder(PlaceOrderCommand command) {
        return place(command).order();
    }
}
