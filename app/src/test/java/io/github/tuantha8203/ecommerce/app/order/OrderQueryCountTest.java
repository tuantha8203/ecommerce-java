package io.github.tuantha8203.ecommerce.app.order;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.tuantha8203.ecommerce.app.IntegrationTest;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.CategoryDocument;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.CategoryDocumentRepository;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.CategoryRef;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.MongoSequenceGenerator;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.ProductDocument;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.ProductDocumentRepository;
import io.github.tuantha8203.ecommerce.app.order.application.port.in.FindOrdersUseCase;
import io.github.tuantha8203.ecommerce.app.order.application.port.in.PlaceOrderCommand;
import io.github.tuantha8203.ecommerce.app.order.application.port.in.PlaceOrderUseCase;
import io.github.tuantha8203.ecommerce.app.order.domain.Order;
import jakarta.persistence.EntityManagerFactory;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * KHÔNG @Transactional: đọc từ persistence context mới, giống request thật.
 * Từ P21 việc đổi entity → domain cũng đọc items: @BatchSize vẫn giữ tổng số câu SQL ≤ 2.
 */
@IntegrationTest
@DisplayName("Số câu SQL khi đọc đơn hàng")
class OrderQueryCountTest {

    private static final int ORDERS = 5;

    @Autowired
    PlaceOrderUseCase placeOrder;

    @Autowired
    FindOrdersUseCase findOrders;

    @Autowired
    ProductDocumentRepository products;

    @Autowired
    CategoryDocumentRepository categories;

    @Autowired
    MongoSequenceGenerator sequences;

    @Autowired
    EntityManagerFactory entityManagerFactory;

    @Autowired
    JdbcClient jdbc;

    String email;
    Long productA;
    Long productB;

    @BeforeEach
    void createOrders() {
        String suffix = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        email = "n1-" + suffix.toLowerCase() + "@example.com";
        CategoryDocument category = categories.findBySlug("ao").orElseThrow();
        productA = products.insert(new ProductDocument(
                        sequences.next("products"),
                        "NA-" + suffix,
                        "A",
                        null,
                        new BigDecimal("100000"),
                        CategoryRef.of(category),
                        Map.of(),
                        Instant.now()))
                .id();
        productB = products.insert(new ProductDocument(
                        sequences.next("products"),
                        "NB-" + suffix,
                        "B",
                        null,
                        new BigDecimal("50000"),
                        CategoryRef.of(category),
                        Map.of(),
                        Instant.now()))
                .id();

        for (int i = 0; i < ORDERS; i++) {
            placeOrder.placeOrder(new PlaceOrderCommand(
                    email, List.of(new PlaceOrderCommand.Line(productA, 1), new PlaceOrderCommand.Line(productB, 2))));
        }
    }

    @AfterEach
    void cleanUp() {
        jdbc.sql("delete from order_items where order_id in (select id from orders where customer_email = :email)")
                .param("email", email)
                .update();
        jdbc.sql("delete from orders where customer_email = :email")
                .param("email", email)
                .update();
        jdbc.sql("delete from order_audit_log where customer_email = :email")
                .param("email", email)
                .update();
        products.deleteAllById(List.of(productA, productB));
    }

    @Test
    @DisplayName("danh sách 5 đơn kèm dòng hàng: tối đa 2 câu SQL, không phải 1 + 5")
    void listingOrdersDoesNotCauseNPlusOne() {
        Statistics statistics = statistics();
        statistics.clear();

        List<Order> orders = findOrders.findRecent(email, 20);

        assertThat(orders).hasSize(ORDERS);
        assertThat(orders).allSatisfy(order -> assertThat(order.lines()).hasSize(2));
        assertThat(orders).extracting(Order::id).isSortedAccordingTo((a, b) -> Long.compare(b, a));
        assertThat(statistics.getPrepareStatementCount())
                .as("số câu SQL khi liệt kê %d đơn", ORDERS)
                .isLessThanOrEqualTo(2);
    }

    @Test
    @DisplayName("một đơn kèm dòng hàng: đúng 1 câu SQL (LEFT JOIN)")
    void singleOrderWithItemsUsesOneQuery() {
        Long orderId = findOrders.findRecent(email, 1).getFirst().id();
        Statistics statistics = statistics();
        statistics.clear();

        Order order = findOrders.getById(orderId);

        assertThat(order.lines()).hasSize(2);
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(1);
    }

    private Statistics statistics() {
        return entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
    }
}
