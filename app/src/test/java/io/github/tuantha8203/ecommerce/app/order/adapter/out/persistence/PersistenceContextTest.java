package io.github.tuantha8203.ecommerce.app.order.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.tuantha8203.ecommerce.app.IntegrationTest;
import io.github.tuantha8203.ecommerce.app.order.domain.Money;
import io.github.tuantha8203.ecommerce.app.order.domain.Order;
import io.github.tuantha8203.ecommerce.app.order.domain.OrderLine;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceUnitUtil;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

/**
 * Bài học P11 (persistence context). Từ P21 nằm ở adapter persistence: chỉ adapter còn biết JPA.
 */
@IntegrationTest
@Transactional
@DisplayName("Persistence context")
class PersistenceContextTest {

    @Autowired
    EntityManager entityManager;

    @Autowired
    OrderJpaRepository orderJpaRepository;

    Long orderId;

    @BeforeEach
    void createOrder() {
        Order order = Order.place(
                "pc-" + UUID.randomUUID() + "@example.com",
                List.of(new OrderLine(1L, "PC-SKU", Money.vnd(150_000), 1)));
        orderId = orderJpaRepository.save(OrderEntity.fromDomain(order)).getId(); // cascade lưu luôn dòng hàng

        entityManager.flush();
        entityManager.clear();
    }

    @Test
    @DisplayName("đọc 2 lần cùng id → cùng một object, chỉ 1 câu SELECT (cache cấp 1)")
    void sameInstanceWithinPersistenceContext() {
        OrderEntity first = entityManager.find(OrderEntity.class, orderId);
        OrderEntity second = entityManager.find(OrderEntity.class, orderId);

        assertThat(second).isSameAs(first);
    }

    @Test
    @DisplayName("sửa entity đang được quản lý → tự UPDATE khi flush, không cần save()")
    void dirtyCheckingWritesChangesWithoutSave() {
        entityManager.find(OrderEntity.class, orderId).changeTotal(new BigDecimal("199000"));

        entityManager.flush();
        entityManager.clear();

        assertThat(entityManager.find(OrderEntity.class, orderId).getTotalAmount())
                .isEqualByComparingTo("199000");
    }

    @Test
    @DisplayName("items LAZY: chỉ được nạp khi thật sự đọc tới")
    void itemsAreLoadedLazily() {
        PersistenceUnitUtil util = entityManager.getEntityManagerFactory().getPersistenceUnitUtil();
        OrderEntity order = entityManager.find(OrderEntity.class, orderId);

        assertThat(util.isLoaded(order, "items")).isFalse();

        assertThat(order.getItems()).hasSize(1);

        assertThat(util.isLoaded(order, "items")).isTrue();
    }
}
