package io.github.tuantha8203.ecommerce.app.order.application.port.out;

import io.github.tuantha8203.ecommerce.app.order.domain.Order;

import java.util.List;
import java.util.Optional;

/**
 * Port ra: ứng dụng cần lưu/đọc đơn. Cách lưu (JPA, JDBC, MongoDB…) là việc của adapter.
 */
public interface OrderRepository {

    /**
     * @return đơn đã lưu, có id
     */
    Order save(Order order);

    Optional<Order> findById(Long id);

    List<Order> findRecentByCustomer(String customerEmail, int limit);
}