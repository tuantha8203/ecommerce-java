package io.github.tuantha8203.ecommerce.app.order;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.tuantha8203.ecommerce.app.IntegrationTest;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceUnitUtil;

import java.math.BigDecimal;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

/**
 * Bài học P11 (persistence context), từ P18 minh hoạ trên Order vì catalog đã sang MongoDB.
 */
@IntegrationTest
@Transactional
@DisplayName("Persistence context")
class PersistenceContextTest {

    @Autowired
    EntityManager entityManager;

    @Autowired
    OrderRepository orderRepository;

    @Autowired
    OrderItemRepository orderItemRepository;

    Long orderId;

    @BeforeEach
    void createOrder() {
        Order order = orderRepository.save(new Order("pc-" + UUID.randomUUID() + "@example.com"));
        orderItemRepository.save(new OrderItem(order, 1L, "PC-SKU", new BigDecimal("150000"), 1));
        orderId = order.getId();

        entityManager.flush(); // ghi mọi thay đổi đang chờ xuống database
        entityManager.clear(); // xoá persistence context: lần đọc sau buộc phải SELECT lại
    }

    @Test
    @DisplayName("đọc 2 lần cùng id → cùng một object, chỉ 1 câu SELECT (cache cấp 1)")
    void sameInstanceWithinPersistenceContext() {
        Order first = entityManager.find(Order.class, orderId);
        Order second = entityManager.find(Order.class, orderId);

        assertThat(second).isSameAs(first);
    }

    @Test
    @DisplayName("sửa entity đang được quản lý → tự UPDATE khi flush, không cần save()")
    void dirtyCheckingWritesChangesWithoutSave() {
        entityManager.find(Order.class, orderId).changeTotal(new BigDecimal("199000"));

        entityManager.flush();
        entityManager.clear();

        assertThat(entityManager.find(Order.class, orderId).getTotalAmount()).isEqualByComparingTo("199000");
    }

    @Test
    @DisplayName("items LAZY: chỉ được nạp khi thật sự đọc tới")
    void itemsAreLoadedLazily() {
        PersistenceUnitUtil util = entityManager.getEntityManagerFactory().getPersistenceUnitUtil();
        Order order = entityManager.find(Order.class, orderId);

        assertThat(util.isLoaded(order, "items")).isFalse();

        assertThat(order.getItems()).hasSize(1);

        assertThat(util.isLoaded(order, "items")).isTrue();
    }
}