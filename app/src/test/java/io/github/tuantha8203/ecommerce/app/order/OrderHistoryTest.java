package io.github.tuantha8203.ecommerce.app.order;

import static io.github.tuantha8203.ecommerce.app.order.SagaAwait.awaitStockReserved;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.contains;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.github.tuantha8203.ecommerce.app.InMemoryProductLookup;
import io.github.tuantha8203.ecommerce.app.IntegrationTest;
import io.github.tuantha8203.ecommerce.app.TestJwts;
import io.github.tuantha8203.ecommerce.app.order.application.port.in.ProjectOrderHistoryUseCase;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

// import TestJwts

/**
 * DoD P49: read model lịch sử đơn (MongoDB) cập nhật từ sự kiện, đo được độ trễ eventual consistency.
 * KHÔNG @Transactional: outbox relay và listener chạy ở thread khác.
 */
@IntegrationTest
@DisplayName("CQRS: read model lịch sử đơn (P49)")
class OrderHistoryTest {

    @Autowired
    WebApplicationContext context;

    @Autowired
    InMemoryProductLookup catalog;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    MongoTemplate mongo;

    @Autowired
    MeterRegistry meters;

    @Autowired
    ProjectOrderHistoryUseCase projector;

    MockMvc mvc;
    String alice;
    String aliceEmail;
    String bob;
    Long productId;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        alice = TestJwts.token("p49-alice-" + suffix, "CUSTOMER").build();
        aliceEmail = "p49-alice-" + suffix + "@ecommerce.local";
        bob = TestJwts.token("p49-bob-" + suffix, "CUSTOMER").build();
        productId = catalog.add("P49-" + suffix.toUpperCase(), "Ao P49", new BigDecimal("150000"));
    }

    @AfterEach
    void cleanUp() {
        jdbc.sql("delete from payments where order_id in (select id from orders where customer_email = :email)")
                .param("email", aliceEmail)
                .update();
        jdbc.sql("delete from order_items where product_id = :id")
                .param("id", productId)
                .update();
        jdbc.sql("delete from orders where customer_email = :email")
                .param("email", aliceEmail)
                .update();
        jdbc.sql("delete from order_audit_log where customer_email = :email")
                .param("email", aliceEmail)
                .update();
        mongo.remove(new Query(Criteria.where("customerEmail").is(aliceEmail)), "order_history");
        catalog.remove(productId);
    }

    @Test
    @DisplayName("đặt rồi thanh toán → read model (sau một lúc) thấy PAID với dòng thời gian [OrderCreated, OrderPaid]")
    void readModelFollowsTheWriteSide() throws Exception {
        Long id = placeAndPay();

        await().atMost(SagaAwait.TIMEOUT)
                .untilAsserted(() -> mvc.perform(
                                get("/api/v1/orders/history").header(HttpHeaders.AUTHORIZATION, bearer(alice)))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$[0].orderId").value(id))
                        .andExpect(jsonPath("$[0].status").value("PAID"))
                        .andExpect(jsonPath("$[0].lines[0].quantity").value(1))
                        .andExpect(jsonPath("$[0].timeline[*].type", contains("OrderCreated", "OrderPaid"))));
    }

    @Test
    @DisplayName("khách khác xem lịch sử của Alice → 403 (P37)")
    void otherCustomerCannotReadSomeoneElsesHistory() throws Exception {
        mvc.perform(get("/api/v1/orders/history")
                        .param("customerEmail", aliceEmail)
                        .header(HttpHeaders.AUTHORIZATION, bearer(bob)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("chiếu lại đúng sự kiện cũ (cùng eventId) → dòng thời gian không bị nhân đôi")
    void replayingAnEventIsIdempotent() throws Exception {
        Long id = placeAndPay();
        awaitTimelineSize(id, 2);
        Map<String, Object> first = timeline(id).getFirst();

        projector.project(
                UUID.fromString((String) first.get("eventId")), (String) first.get("type"), id, Instant.parse((String)
                        first.get("occurredAt")));

        assertThat(timeline(id)).hasSize(2);
    }

    @Test
    @DisplayName("DoD: đo được độ trễ eventual consistency – mỗi mốc < 5s, Timer có số liệu")
    void eventualConsistencyLagIsMeasured() throws Exception {
        Long id = placeAndPay();
        awaitTimelineSize(id, 2);

        for (Map<String, Object> entry : timeline(id)) {
            Duration lag = Duration.between(
                    Instant.parse((String) entry.get("occurredAt")), Instant.parse((String) entry.get("projectedAt")));
            System.out.printf("P49 lag %s: %d ms%n", entry.get("type"), lag.toMillis());
            assertThat(lag).isPositive().isLessThan(Duration.ofSeconds(5));
        }
        Timer timer = meters.get("order.history.projection.lag").timer();
        System.out.printf(
                "P49 Timer: count=%d, mean=%.0f ms, max=%.0f ms%n",
                timer.count(), timer.mean(TimeUnit.MILLISECONDS), timer.max(TimeUnit.MILLISECONDS));
        // Timer dùng chung cả context: gồm cả sự kiện của test khác, kể cả lúc consumer vừa khởi động và đang đuổi
        // backlog (vọt lên vài giây). Chỉ assert trên sự kiện CỦA test này (vòng for ở trên); Timer để quan sát.
        assertThat(timer.count()).isGreaterThanOrEqualTo(2);
    }

    private Long placeAndPay() throws Exception {
        String body = mvc.perform(post("/api/v1/orders")
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\":[{\"productId\":%d,\"quantity\":1}]}".formatted(productId)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        Long id = ((Number) JsonPath.read(body, "$.id")).longValue();
        awaitStockReserved(jdbc, id);
        mvc.perform(post("/api/v1/orders/{id}/payments", id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"method\":\"FAKE_CARD\",\"token\":\"tok_ok\"}"))
                .andExpect(status().isOk());
        return id;
    }

    private void awaitTimelineSize(Long id, int size) {
        await().atMost(SagaAwait.TIMEOUT)
                .untilAsserted(() -> assertThat(timeline(id)).hasSize(size));
    }

    private List<Map<String, Object>> timeline(Long id) throws Exception {
        String body = mvc.perform(get("/api/v1/orders/history").header(HttpHeaders.AUTHORIZATION, bearer(alice)))
                .andReturn()
                .getResponse()
                .getContentAsString();
        List<List<Map<String, Object>>> found = JsonPath.read(body, "$[?(@.orderId == %d)].timeline".formatted(id));
        return found.isEmpty() ? List.of() : found.getFirst();
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }
}
