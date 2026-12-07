package io.github.tuantha8203.ecommerce.app.order;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderRepository extends JpaRepository<Order, Long> {

    /**
     * N đơn mới nhất của một khách. Limit → LIMIT trong SQL. Dòng hàng KHÔNG được nạp ở đây.
     */
    List<Order> findByCustomerEmailOrderByIdDesc(String customerEmail, Limit limit);

    /**
     * Một đơn kèm dòng hàng trong MỘT câu LEFT JOIN. Không phân trang nên fetch join là an toàn.
     */
    @EntityGraph(attributePaths = "items")
    Optional<Order> findWithItemsById(Long id);
}