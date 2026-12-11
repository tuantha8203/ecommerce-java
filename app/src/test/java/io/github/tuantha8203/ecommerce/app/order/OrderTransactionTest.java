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
import io.github.tuantha8203.ecommerce.app.order.application.port.in.PlaceOrderCommand;
import io.github.tuantha8203.ecommerce.app.order.application.port.in.PlaceOrderUseCase;
import io.github.tuantha8203.ecommerce.app.order.domain.Money;
import io.github.tuantha8203.ecommerce.app.order.domain.Order;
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
 * CỐ Ý KHÔNG có @Transactional: test nhìn database SAU KHI transaction của use case đã commit/rollback thật.
 * Từ P21 test gọi qua port vào (PlaceOrderUseCase), giống adapter REST.
 */
@IntegrationTest
@DisplayName("Transaction khi tạo đơn")
class OrderTransactionTest {

    private static final long MISSING_PRODUCT_ID = 999_999L;

    @Autowired
    PlaceOrderUseCase placeOrder;

    @Autowired
    ProductDocumentRepository products;

    @Autowired
    CategoryDocumentRepository categories;

    @Autowired
    MongoSequenceGenerator sequences;

    @Autowired
    JdbcClient jdbc;

    String email;
    Long productId;

    @BeforeEach
    void createProduct() {
        String suffix = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        email = "tx-" + suffix.toLowerCase() + "@example.com";
        CategoryDocument category = categories.findBySlug("ao").orElseThrow();
        productId = products.insert(new ProductDocument(
                        sequences.next("products"),
                        "TX-" + suffix,
                        "Ao test",
                        null,
                        new BigDecimal("100000"),
                        CategoryRef.of(category),
                        Map.of(),
                        Instant.now()))
                .id();
    }

    @AfterEach
    void cleanUp() {
        jdbc.sql("delete from order_items where product_id = :productId")
                .param("productId", productId)
                .update();
        jdbc.sql("delete from orders where customer_email = :email")
                .param("email", email)
                .update();
        jdbc.sql("delete from order_audit_log where customer_email = :email")
                .param("email", email)
                .update();
        products.deleteById(productId);
    }

    @Test
    @DisplayName("đơn hợp lệ: 1 dòng orders, đủ order_items, tổng tiền đúng trong database")
    void validOrderIsCommitted() {
        Order order = placeOrder.placeOrder(
                command(new PlaceOrderCommand.Line(productId, 2), new PlaceOrderCommand.Line(productId, 1)));

        assertThat(order.total()).isEqualTo(Money.vnd(300_000));
        assertThat(countOrders()).isEqualTo(1);
        assertThat(countItems()).isEqualTo(2);
        BigDecimal totalInDatabase = jdbc.sql("select total_amount from orders where id = :id")
                .param("id", order.id())
                .query(BigDecimal.class)
                .single();
        assertThat(totalInDatabase).isEqualByComparingTo("300000");
    }

    @Test
    @DisplayName("dòng thứ 2 lỗi: không còn orders hay order_items nào")
    void failureMidwayLeavesNothing() {
        PlaceOrderCommand command =
                command(new PlaceOrderCommand.Line(productId, 1), new PlaceOrderCommand.Line(MISSING_PRODUCT_ID, 1));

        assertThatThrownBy(() -> placeOrder.placeOrder(command))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining(String.valueOf(MISSING_PRODUCT_ID));

        assertThat(countOrders()).isZero();
        assertThat(countItems()).isZero();
    }

    @Test
    @DisplayName("REQUIRES_NEW: bản ghi audit vẫn còn dù đặt hàng thất bại")
    void auditSurvivesFailure() {
        PlaceOrderCommand command = command(new PlaceOrderCommand.Line(MISSING_PRODUCT_ID, 1));

        assertThatThrownBy(() -> placeOrder.placeOrder(command)).isInstanceOf(ResourceNotFoundException.class);

        assertThat(countOrders()).isZero();
        assertThat(jdbc.sql("select count(*) from order_audit_log where customer_email = :email")
                        .param("email", email)
                        .query(Long.class)
                        .single())
                .isEqualTo(1);
    }

    private PlaceOrderCommand command(PlaceOrderCommand.Line... lines) {
        return new PlaceOrderCommand(email, List.of(lines));
    }

    private long countOrders() {
        return jdbc.sql("select count(*) from orders where customer_email = :email")
                .param("email", email)
                .query(Long.class)
                .single();
    }

    private long countItems() {
        return jdbc.sql("select count(*) from order_items where product_id = :productId")
                .param("productId", productId)
                .query(Long.class)
                .single();
    }
}
