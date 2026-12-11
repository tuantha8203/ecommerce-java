package io.github.tuantha8203.ecommerce.app.order.application.port.in;

import io.github.tuantha8203.ecommerce.app.order.domain.Order;

/**
 * Port vào: các bước trong vòng đời đơn hàng. Bước chuyển sai → IllegalOrderStatusTransitionException.
 */
public interface ChangeOrderStatusUseCase {

    Order pay(Long orderId);

    Order ship(Long orderId);

    Order deliver(Long orderId);

    Order cancel(Long orderId);
}
