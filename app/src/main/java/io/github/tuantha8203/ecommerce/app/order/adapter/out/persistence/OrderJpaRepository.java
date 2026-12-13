package io.github.tuantha8203.ecommerce.app.order.adapter.out.persistence;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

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

    /**
     * P33. SQL thuần: hai cột expiry_* là chuyện vận hành của job, không map vào OrderEntity (domain không cần biết).
     * Dùng index (status, created_at) ở V15.
     * P47: bỏ qua đơn có saga đang chờ kho (RESERVING_STOCK / RELEASING_STOCK), nếu không chúng chiếm hết batch.
     */
    @Query(value = """
        select id from orders
        where status = 'PENDING' and created_at < :cutoff and expiry_failed_at is null
        and not exists (select 1 from checkout_saga s where s.order_id = orders.id and s.state in ('RESERVING_STOCK', 'RELEASING_STOCK'))
        order by created_at, id
        limit :limit\
        """, nativeQuery = true)
    List<Long> findExpirableIds(@Param("cutoff") Instant cutoff, @Param("limit") int limit);

    /**
     * "and status = 'PENDING'": đơn đã được huỷ/thanh toán ở nơi khác thì không gắn nhãn lỗi.
     */
    @Modifying
    @Query(value = """
        update orders set expiry_failed_at = :at, expiry_error = :error
        where id = :id and status = 'PENDING'\
        """, nativeQuery = true)
    int markExpiryFailed(@Param("id") Long id, @Param("error") String error, @Param("at") Instant at);
}
