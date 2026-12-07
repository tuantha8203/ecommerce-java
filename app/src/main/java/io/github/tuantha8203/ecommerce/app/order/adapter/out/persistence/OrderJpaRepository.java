package io.github.tuantha8203.ecommerce.app.order.adapter.out.persistence;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

interface OrderJpaRepository extends JpaRepository<OrderEntity, Long> {

    /**
     * N đơn mới nhất; dòng hàng nạp sau bằng @BatchSize (P16): tổng 2 câu SQL.
     */
    List<OrderEntity> findByCustomerEmailOrderByIdDesc(String customerEmail, Limit limit);

    /**
     * Một đơn kèm dòng hàng trong MỘT câu LEFT JOIN (P16).
     */
    @EntityGraph(attributePaths = "items")
    Optional<OrderEntity> findWithItemsById(Long id);
}