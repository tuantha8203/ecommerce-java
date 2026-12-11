package io.github.tuantha8203.ecommerce.app.order.adapter.out.persistence;

import io.github.tuantha8203.ecommerce.app.order.application.port.out.OrderExpiryStore;
import io.github.tuantha8203.ecommerce.app.order.application.port.out.OrderRepository;
import io.github.tuantha8203.ecommerce.app.order.domain.Order;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Cài đặt port OrderRepository (và OrderExpiryStore, P33) bằng JPA: đổi domain ↔ entity ở ranh giới.
 */
@Repository
class JpaOrderRepositoryAdapter implements OrderRepository, OrderExpiryStore {

    private static final int MAX_ERROR_LENGTH = 500;

    private final OrderJpaRepository jpa;

    JpaOrderRepositoryAdapter(OrderJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public Order save(Order order) {
        return jpa.save(OrderEntity.fromDomain(order)).toDomain();
    }

    /**
     * Entity đã nằm trong persistence context (findById trước đó, cùng transaction): findById trả đúng object đó,
     * với version đã đọc. Đổi status → lúc commit Hibernate gửi UPDATE … WHERE id = ? AND version = ?.
     */
    @Override
    public Order update(Order order) {
        OrderEntity entity = jpa.findById(order.id())
                .orElseThrow(() -> new IllegalStateException("Đơn #" + order.id() + " không còn để cập nhật"));
        entity.changeStatus(order.status());
        return entity.toDomain();
    }

    @Override
    public Optional<Order> findById(Long id) {
        return jpa.findWithItemsById(id).map(OrderEntity::toDomain);
    }

    @Override
    public List<Order> findRecentByCustomer(String customerEmail, int limit) {
        return jpa.findByCustomerEmailOrderByIdDesc(customerEmail, Limit.of(limit)).stream()
                .map(OrderEntity::toDomain) // đọc items ở đây → @BatchSize nạp dòng hàng của mọi đơn trong 1 câu
                .toList();
    }

    @Override
    public List<Long> findExpirable(Instant cutoff, int limit) {
        return jpa.findExpirableIds(cutoff, limit);
    }

    /**
     * Transaction riêng: người gọi (job) không có transaction, và việc huỷ đơn vừa rollback.
     */
    @Override
    @Transactional
    public void markExpiryFailed(Long orderId, String reason, Instant at) {
        String error = reason == null ? "(không có thông báo lỗi)" : reason;
        jpa.markExpiryFailed(
                orderId, error.length() <= MAX_ERROR_LENGTH ? error : error.substring(0, MAX_ERROR_LENGTH), at);
    }
}
