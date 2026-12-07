package io.github.tuantha8203.ecommerce.app.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.tuantha8203.ecommerce.app.IntegrationTest;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.CategoryDocument;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.CategoryDocumentRepository;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.CategoryRef;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.MongoSequenceGenerator;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.ProductDocument;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.ProductDocumentRepository;
import io.github.tuantha8203.ecommerce.app.shared.error.ResourceNotFoundException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * CỐ Ý KHÔNG có @Transactional ở đây: test phải nhìn database SAU KHI transaction của service
 * đã commit hoặc rollback thật. Vì vậy phải tự dọn dữ liệu trong @AfterEach.
 * Sản phẩm nằm ở MongoDB (P18), đơn hàng nằm ở PostgreSQL.
 */
@IntegrationTest
@DisplayName("Transaction khi tạo đơn")
class OrderTransactionTest {

    private static final long MISSING_PRODUCT_ID = 999_999L;

    @Autowired
    OrderService orderService;

    @Autowired
    ProductDocumentRepository products;

    @Autowired
    CategoryDocumentRepository categories;

    @Autowired
    MongoSequenceGenerator sequences;

    /**
     * Đọc thẳng PostgreSQL bằng SQL, không qua persistence context của JPA.
     */
    @Autowired
    JdbcClient jdbc;

    String email;
    Long productId;

    @BeforeEach
    void createProduct() {
        String suffix = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        email = "tx-" + suffix.toLowerCase() + "@example.com";
        CategoryDocument category = categories.findBySlug("ao").orElseThrow();
        productId = products.insert(new ProductDocument(sequences.next("products"), "TX-" + suffix, "Ao test", null, new BigDecimal("100000"), CategoryRef.of(category), Map.of(), Instant.now())).id();
    }

    @AfterEach
    void cleanUp() {
        jdbc.sql("delete from order_items where product_id = :productId").param("productId", productId).update();
        jdbc.sql("delete from orders where customer_email = :email").param("email", email).update();
        jdbc.sql("delete from order_audit_log where customer_email = :email").param("email", email).update();
        products.deleteById(productId);
    }

    @Test
    @DisplayName("đơn hợp lệ: 1 dòng orders, đủ order_items, tổng tiền đã được UPDATE")
    void validOrderIsCommitted() {
        OrderResponse order = orderService.create(request(new CreateOrderRequest.Line(productId, 2), new CreateOrderRequest.Line(productId, 1)));

        assertThat(order.total()).isEqualByComparingTo("300000");
        assertThat(countOrders()).isEqualTo(1);
        assertThat(countItems()).isEqualTo(2);
        BigDecimal totalInDatabase = jdbc.sql("select total_amount from orders where id = :id").param("id", order.id()).query(BigDecimal.class).single();
        assertThat(totalInDatabase).isEqualByComparingTo("300000");
    }

    @Test
    @DisplayName("dòng thứ 2 lỗi: không còn orders hay order_items nào (rollback toàn bộ)")
    void failureMidwayRollsBackEverything() {
        CreateOrderRequest request = request(new CreateOrderRequest.Line(productId, 1), new CreateOrderRequest.Line(MISSING_PRODUCT_ID, 1));

        assertThatThrownBy(() -> orderService.create(request)).isInstanceOf(ResourceNotFoundException.class).hasMessageContaining(String.valueOf(MISSING_PRODUCT_ID));

        assertThat(countOrders()).isZero();
        assertThat(countItems()).isZero();
    }

    @Test
    @DisplayName("REQUIRES_NEW: bản ghi audit vẫn còn dù đơn bị rollback")
    void auditSurvivesRollback() {
        CreateOrderRequest request = request(new CreateOrderRequest.Line(MISSING_PRODUCT_ID, 1));

        assertThatThrownBy(() -> orderService.create(request)).isInstanceOf(ResourceNotFoundException.class);

        assertThat(countOrders()).isZero();
        assertThat(jdbc.sql("select count(*) from order_audit_log where customer_email = :email").param("email", email).query(Long.class).single()).isEqualTo(1);
    }

    private CreateOrderRequest request(CreateOrderRequest.Line... lines) {
        return new CreateOrderRequest(email, List.of(lines));
    }

    private long countOrders() {
        return jdbc.sql("select count(*) from orders where customer_email = :email").param("email", email).query(Long.class).single();
    }

    private long countItems() {
        return jdbc.sql("select count(*) from order_items where product_id = :productId").param("productId", productId).query(Long.class).single();
    }
}