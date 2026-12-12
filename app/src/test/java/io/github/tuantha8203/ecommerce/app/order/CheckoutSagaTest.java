package io.github.tuantha8203.ecommerce.app.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.github.tuantha8203.ecommerce.app.InMemoryProductLookup;
import io.github.tuantha8203.ecommerce.app.IntegrationTest;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;

/**
 * DoD P47a: giữ hàng bất đồng bộ qua saga (order → inventory.commands → inventory → inventory.events → order).
 * KHÔNG @Transactional: outbox relay và listener chạy ở thread khác, phải commit thật.
 */
@IntegrationTest
@DisplayName("Saga checkout (P47a): giữ hàng bất đồng bộ qua Kafka")
class CheckoutSagaTest {

    private static final Duration SAGA_TIMEOUT = Duration.ofSeconds(30);

    @Autowired
    MockMvc mockMvc;

    @Autowired
    InMemoryProductLookup catalog;

    @Autowired
    JdbcClient jdbc;

    String emailPrefix;
    Long plenty;
    Long scarce;

    @BeforeEach
    void createProducts() {
        String suffix = UUID.randomUUID().toString().substring(0, 8).toLowerCase();
        emailPrefix = "saga-" + suffix + "-";
        plenty = catalog.add("SGA-" + suffix.toUpperCase(), "Nhieu hang", new BigDecimal("100000"));
        scarce = catalog.add("SGB-" + suffix.toUpperCase(), "It hang", new BigDecimal("50000"));
        insertStock(plenty, 10);
        insertStock(scarce, 1);
    }

    @AfterEach
    void cleanUp() {
        List<Long> products = List.of(plenty, scarce);
        String like = emailPrefix + "%";
        jdbc.sql("delete from order_items where product_id in (:ids)")
                .param("ids", products)
                .update();
        jdbc.sql("delete from orders where customer_email like :like")
                .param("like", like)
                .update(); // saga: CASCADE
        jdbc.sql("delete from order_audit_log where customer_email like :like")
                .param("like", like)
                .update();
        jdbc.sql("delete from stock_items where product_id in (:ids)")
                .param("ids", products)
                .update();
        products.forEach(catalog::remove);
    }

    @Test
    @DisplayName("đủ hàng: 201 PENDING ngay, rồi saga STOCK_RESERVED và kho giữ đúng số")
    void reservesStockAsynchronously() throws Exception {
        Long orderId = placeOrder("""
                [{"productId":%d,"quantity":3}]""".formatted(plenty));

        awaitSagaState(orderId, "STOCK_RESERVED");

        assertThat(orderStatus(orderId)).isEqualTo("PENDING");
        assertThat(stock(plenty)).containsEntry("available", 7).containsEntry("reserved", 3);
    }

    @Test
    @DisplayName("một dòng thiếu hàng: đơn bị huỷ, dòng còn lại KHÔNG bị giữ (all-or-nothing)")
    void rejectsWholeOrderWhenOneLineIsShort() throws Exception {
        Long orderId = placeOrder("""
                [{"productId":%d,"quantity":2},{"productId":%d,"quantity":5}]""".formatted(plenty, scarce));

        awaitSagaState(orderId, "CANCELLED");

        assertThat(orderStatus(orderId)).isEqualTo("CANCELLED");
        assertThat(stock(plenty)).containsEntry("available", 10).containsEntry("reserved", 0);
        assertThat(stock(scarce)).containsEntry("available", 1).containsEntry("reserved", 0);
    }

    private Long placeOrder(String itemsJson) throws Exception {
        String body = mockMvc.perform(post("/api/v1/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"customerEmail":"%s","items":%s}
                                """.formatted(emailPrefix + "buyer@example.com", itemsJson)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private void awaitSagaState(Long orderId, String expected) {
        await().atMost(SAGA_TIMEOUT)
                .untilAsserted(() -> assertThat(jdbc.sql("select state from checkout_saga where order_id = :id")
                                .param("id", orderId)
                                .query(String.class)
                                .optional())
                        .contains(expected));
    }

    private String orderStatus(Long orderId) {
        return jdbc.sql("select status from orders where id = :id")
                .param("id", orderId)
                .query(String.class)
                .single();
    }

    private Map<String, Object> stock(Long productId) {
        return jdbc.sql("select available, reserved from stock_items where product_id = :id")
                .param("id", productId)
                .query()
                .singleRow();
    }

    private void insertStock(Long productId, int available) {
        jdbc.sql("insert into stock_items (product_id, available) values (:id, :available)")
                .param("id", productId)
                .param("available", available)
                .update();
    }
}
