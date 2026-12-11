package io.github.tuantha8203.ecommerce.app.order.application.port.in;

import io.github.tuantha8203.ecommerce.app.order.domain.Order;
import java.util.List;

public interface FindOrdersUseCase {

    Order getById(Long id);

    /**
     * Các đơn gần nhất của một khách, mới nhất trước.
     */
    List<Order> findRecent(String customerEmail, int limit);
}
