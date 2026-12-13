package io.github.tuantha8203.ecommerce.app.order;

import static io.github.tuantha8203.ecommerce.app.order.SagaAwait.awaitStockReserved;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.tuantha8203.ecommerce.app.InMemoryProductLookup;
import io.github.tuantha8203.ecommerce.app.IntegrationTest;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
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
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * DoD P48: payment chậm → circuit mở → API trả lỗi nhanh, không gọi cổng nữa.
 * Cấu hình thu nhỏ (timeout 300ms, 3 lời gọi) → context riêng, circuit không ảnh hưởng test khác.
 */
@IntegrationTest
@TestPropertySource(
        properties = {
            "payment.fake-card.read-timeout=300ms",
            "resilience4j.circuitbreaker.instances.payment.sliding-window-size=3",
            "resilience4j.circuitbreaker.instances.payment.minimum-number-of-calls=3",
            "resilience4j.bulkhead.instances.payment.max-concurrent-calls=2",
        })
@DisplayName("Resilience cho lời gọi payment (P48)")
class PaymentResilienceTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    InMemoryProductLookup catalog;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    CircuitBreakerRegistry circuitBreakers;

    String email;
    Long productId;

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        email = "cb-" + suffix + "@example.com";
        productId = catalog.add("CB-" + suffix.toUpperCase(), "Hang cb", new BigDecimal("100000"));
        circuit().reset();
    }

    @AfterEach
    void cleanUp() {
        circuit().reset();
        jdbc.sql("delete from payments where order_id in (select id from orders where customer_email = :email)")
                .param("email", email)
                .update();
        jdbc.sql("delete from order_items where product_id = :id")
                .param("id", productId)
                .update();
        jdbc.sql("delete from orders where customer_email = :email")
                .param("email", email)
                .update();
        jdbc.sql("delete from order_audit_log where customer_email = :email")
                .param("email", email)
                .update();
        catalog.remove(productId);
    }

    @Test
    @DisplayName("DoD: 3 lần cổng chậm → circuit OPEN → lần sau 503 ngay (< 100ms), cổng không bị gọi")
    void slowGatewayOpensCircuitAndFailsFast() throws Exception {
        Long id = createOrder();

        for (int i = 0; i < 3; i++) {
            long elapsed = timed(() -> pay(id, "tok_slow").andExpect(status().isServiceUnavailable()));
            assertThat(Duration.ofMillis(elapsed)).isGreaterThanOrEqualTo(Duration.ofMillis(300)); // chờ đủ timeout
        }
        assertThat(circuit().getState()).isEqualTo(CircuitBreaker.State.OPEN);

        long elapsed = timed(() -> pay(id, "tok_ok") // thẻ tốt cũng bị chặn: circuit mở thì không gọi cổng
                .andExpect(status().isServiceUnavailable())
                .andExpect(header().string("Retry-After", "30"))
                .andExpect(jsonPath("$.detail")
                        .value("Cổng thanh toán đang lỗi liên tục, tạm ngừng gọi (circuit breaker mở)")));
        assertThat(Duration.ofMillis(elapsed)).isLessThan(Duration.ofMillis(100));
        assertThat(paymentCount(id)).isZero();
    }

    @Test
    @DisplayName("lỗi của khách (phương thức sai, 422) không làm circuit mở")
    void clientErrorsDoNotOpenCircuit() throws Exception {
        Long id = createOrder();

        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post("/api/v1/orders/{id}/payments", id)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"method\":\"BITCOIN\"}"))
                    .andExpect(status().is(422));
        }
        assertThat(circuit().getState()).isEqualTo(CircuitBreaker.State.CLOSED);
        pay(id, "tok_ok").andExpect(status().isOk());
    }

    @Test
    @DisplayName("retry: cổng chập chờn (lỗi tạm thời) → thử lại thành công, khách nhận 200, chỉ 1 lần trừ tiền")
    void transientFailureIsRetried() throws Exception {
        Long id = createOrder();

        pay(id, "tok_flaky").andExpect(status().isOk());

        assertThat(paymentCount(id)).isEqualTo(1); // lần lỗi xảy ra TRƯỚC khi lưu → không có dòng thừa
        assertThat(circuit().getState()).isEqualTo(CircuitBreaker.State.CLOSED);
    }

    @Test
    @DisplayName("retry: cổng sập hẳn → thử 3 lần (chờ 200ms, 400ms) rồi 503; 3 lần thử = 3 lỗi → circuit mở")
    void unavailableGatewayIsRetriedThenGivesUp() throws Exception {
        Long id = createOrder();

        long elapsed = timed(() -> pay(id, "tok_unavailable").andExpect(status().isServiceUnavailable()));

        assertThat(Duration.ofMillis(elapsed)).isGreaterThanOrEqualTo(Duration.ofMillis(600)); // 200 + 400
        assertThat(paymentCount(id)).isZero();
        assertThat(circuit().getState()).isEqualTo(CircuitBreaker.State.OPEN);
    }

    @Test
    @DisplayName("retry: timeout KHÔNG được thử lại (có thể đã trừ tiền) → đúng 1 lần gọi cổng")
    void timeoutIsNotRetried() throws Exception {
        Long id = createOrder();

        long elapsed = timed(() -> pay(id, "tok_slow").andExpect(status().isServiceUnavailable()));

        assertThat(Duration.ofMillis(elapsed))
                .isLessThan(Duration.ofMillis(600)); // 1 × 300ms, không phải 3 × 300 + chờ
        assertThat(circuit().getMetrics().getNumberOfFailedCalls()).isEqualTo(1);
    }

    @Test
    @DisplayName("bulkhead: 4 thanh toán cùng lúc khi cổng chậm, chỉ 2 được gọi cổng; 2 bị từ chối ngay (< 100ms)")
    void bulkheadRejectsExcessConcurrentCalls() throws Exception {
        Long id = createOrder();
        CountDownLatch start = new CountDownLatch(1);
        List<Future<long[]>> results = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(4)) {
            for (int i = 0; i < 4; i++) {
                results.add(pool.submit(() -> {
                    start.await();
                    long begin = System.nanoTime();
                    MockHttpServletResponse response =
                            pay(id, "tok_slow").andReturn().getResponse();
                    long millis = Duration.ofNanos(System.nanoTime() - begin).toMillis();
                    boolean rejected = response.getContentAsString().contains("Quá nhiều thanh toán");
                    return new long[] {response.getStatus(), millis, rejected ? 1 : 0};
                }));
            }
            start.countDown();
        }

        List<long[]> outcomes = new ArrayList<>();
        for (Future<long[]> result : results) {
            outcomes.add(result.get());
        }
        assertThat(outcomes).allSatisfy(o -> assertThat(o[0]).isEqualTo(503));
        assertThat(outcomes)
                .filteredOn(o -> o[2] == 1)
                .hasSize(2)
                .allSatisfy(o -> assertThat(o[1]).isLessThan(100));
        assertThat(outcomes)
                .filteredOn(o -> o[2] == 0)
                .hasSize(2)
                .allSatisfy(o -> assertThat(o[1]).isGreaterThanOrEqualTo(300));
    }

    private CircuitBreaker circuit() {
        return circuitBreakers.circuitBreaker("payment");
    }

    private Long createOrder() throws Exception {
        String body = mockMvc.perform(post("/api/v1/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"customerEmail\":\"%s\",\"items\":[{\"productId\":%d,\"quantity\":1}]}"
                                .formatted(email, productId)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        Long id = ((Number) JsonPath.read(body, "$.id")).longValue();
        awaitStockReserved(jdbc, id);
        return id;
    }

    private ResultActions pay(Long orderId, String token) throws Exception {
        return mockMvc.perform(post("/api/v1/orders/{id}/payments", orderId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"method\":\"FAKE_CARD\",\"token\":\"%s\"}".formatted(token)));
    }

    private long paymentCount(Long orderId) {
        return jdbc.sql("select count(*) from payments where order_id = :id")
                .param("id", orderId)
                .query(Long.class)
                .single();
    }

    /** Thời gian chạy (ms) của một request. */
    private static long timed(ThrowingRunnable action) throws Exception {
        long start = System.nanoTime();
        action.run();
        return Duration.ofNanos(System.nanoTime() - start).toMillis();
    }

    @FunctionalInterface
    interface ThrowingRunnable {
        void run() throws Exception;
    }
}
