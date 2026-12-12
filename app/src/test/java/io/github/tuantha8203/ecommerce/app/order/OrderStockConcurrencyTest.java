package io.github.tuantha8203.ecommerce.app.order;

import static io.github.tuantha8203.ecommerce.app.order.SagaAwait.awaitSagaState;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * DoD P26: nhiều người cùng mua một món ít hàng. KHÔNG @Transactional: mỗi đơn commit thật.
 * P47: giữ hàng qua saga → API luôn 201; kết quả "ai mua được" nằm ở trạng thái saga (STOCK_RESERVED / CANCELLED).
 */
@IntegrationTest
@DisplayName("Giữ hàng khi đặt hàng đồng thời (mặc định: pessimistic, ADR-003)")
class OrderStockConcurrencyTest {

    private static final int STOCK = 10;
    private static final int BUYERS = 50;

    @Autowired
    MockMvc mockMvc;

    @Autowired
    InMemoryProductLookup catalog;

    @Autowired
    JdbcClient jdbc;

    String emailPrefix;
    Long productId;

    @BeforeEach
    void createProductWithStock() {
        String suffix = UUID.randomUUID().toString().substring(0, 8).toLowerCase();
        emailPrefix = "stock-" + suffix + "-";
        productId = catalog.add("STK-" + suffix.toUpperCase(), "Hang hiem", new BigDecimal("100000"));
        jdbc.sql("insert into stock_items (product_id, available) values (:id, :available)")
                .param("id", productId)
                .param("available", STOCK)
                .update();
    }

    @AfterEach
    void cleanUp() {
        String like = emailPrefix + "%";
        jdbc.sql("delete from order_items where product_id = :id")
                .param("id", productId)
                .update();
        jdbc.sql("delete from orders where customer_email like :like")
                .param("like", like)
                .update();
        jdbc.sql("delete from order_audit_log where customer_email like :like")
                .param("like", like)
                .update();
        jdbc.sql("delete from stock_items where product_id = :id")
                .param("id", productId)
                .update();
        catalog.remove(productId);
    }

    @Test
    @DisplayName(
            "50 người cùng mua 1 cái, kho có 10: 50 đơn được nhận, đúng 10 giữ được hàng, 40 bị huỷ, không bán quá")
    void exactlyStockManyOrdersSucceed() throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> results = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(BUYERS)) {
            for (int i = 0; i < BUYERS; i++) {
                String email = emailPrefix + i + "@example.com";
                results.add(pool.submit(() -> {
                    start.await();
                    return order(email, 1).andReturn().getResponse().getStatus();
                }));
            }
            start.countDown();
        }

        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> result : results) {
            statuses.add(result.get());
        }
        assertThat(statuses).containsOnly(201); // P47: API chỉ nhận đơn, kho quyết định sau

        await().atMost(Duration.ofSeconds(60))
                .untilAsserted(() -> assertThat(sagaStates())
                        .containsEntry("STOCK_RESERVED", (long) STOCK)
                        .containsEntry("CANCELLED", (long) (BUYERS - STOCK))
                        .doesNotContainKey("RESERVING_STOCK"));

        Map<String, Object> stock = jdbc.sql(
                        "select available, reserved, version from stock_items where product_id = :id")
                .param("id", productId)
                .query()
                .singleRow();
        assertThat(stock)
                .containsEntry("available", 0)
                .containsEntry("reserved", STOCK)
                .containsEntry("version", 10L); // 40 lần thiếu hàng đã rollback, không tăng version
    }

    @Test
    @DisplayName("mua nhiều hơn số còn: đơn được nhận (201) rồi bị huỷ, tồn kho không đổi")
    void orderingMoreThanAvailableIsRejected() throws Exception {
        jdbc.sql("update stock_items set available = 1 where product_id = :id")
                .param("id", productId)
                .update();

        String body = order(emailPrefix + "x@example.com", 2)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        Long orderId = ((Number) JsonPath.read(body, "$.id")).longValue();

        awaitSagaState(jdbc, orderId, "CANCELLED");

        assertThat(jdbc.sql("select status from orders where id = :id")
                        .param("id", orderId)
                        .query(String.class)
                        .single())
                .isEqualTo("CANCELLED");
        assertThat(jdbc.sql("select available from stock_items where product_id = :id")
                        .param("id", productId)
                        .query(Integer.class)
                        .single())
                .isEqualTo(1);
    }

    /** Đếm saga theo trạng thái, chỉ của các đơn trong test này. */
    private Map<String, Long> sagaStates() {
        Map<String, Long> counts = new java.util.HashMap<>();
        jdbc.sql("""
                        select s.state, count(*) as n
                        from checkout_saga s join orders o on o.id = s.order_id
                        where o.customer_email like :like
                        group by s.state
                        """)
                .param("like", emailPrefix + "%")
                .query((rs, rowNum) -> Map.entry(rs.getString("state"), rs.getLong("n")))
                .list()
                .forEach(e -> counts.put(e.getKey(), e.getValue()));
        return counts;
    }

    private ResultActions order(String email, int quantity) throws Exception {
        return mockMvc.perform(
                post("/api/v1/orders").contentType(MediaType.APPLICATION_JSON).content("""
                    {"customerEmail":"%s","items":[{"productId":%d,"quantity":%d}]}
                    """.formatted(
                                email, productId, quantity)));
    }
}
