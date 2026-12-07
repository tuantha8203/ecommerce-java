package io.github.tuantha8203.ecommerce.app.order.adapter.out.persistence;

import io.github.tuantha8203.ecommerce.app.order.application.port.out.OrderRepository;
import io.github.tuantha8203.ecommerce.app.order.domain.Order;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Repository;

/**
 * Cài đặt port OrderRepository bằng JPA: đổi domain ↔ entity ở ranh giới.
 */
@Repository
class JpaOrderRepositoryAdapter implements OrderRepository {

    private final OrderJpaRepository jpa;

    JpaOrderRepositoryAdapter(OrderJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public Order save(Order order) {
        return jpa.save(OrderEntity.fromDomain(order)).toDomain();
    }

    @Override
    public Optional<Order> findById(Long id) {
        return jpa.findWithItemsById(id).map(OrderEntity::toDomain);
    }

    @Override
    public List<Order> findRecentByCustomer(String customerEmail, int limit) {
        return jpa.findByCustomerEmailOrderByIdDesc(customerEmail, Limit.of(limit)).stream().map(OrderEntity::toDomain) // đọc items ở đây → @BatchSize nạp dòng hàng của mọi đơn trong 1 câu
                .toList();
    }
}