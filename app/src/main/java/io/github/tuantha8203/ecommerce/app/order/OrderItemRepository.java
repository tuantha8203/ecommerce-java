package io.github.tuantha8203.ecommerce.app.order;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderItemRepository extends JpaRepository<OrderItem, Long> {

    /**
     * Derived query theo đường dẫn thuộc tính order.id: where order_id = ? order by id
     */
    List<OrderItem> findByOrderIdOrderByIdAsc(Long orderId);
}