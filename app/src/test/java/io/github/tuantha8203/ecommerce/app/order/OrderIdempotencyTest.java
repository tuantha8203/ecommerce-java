package io.github.tuantha8203.ecommerce.app.order;

import static io.github.tuantha8203.ecommerce.app.order.SagaAwait.awaitSagaState;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.github.tuantha8203.ecommerce.app.InMemoryProductLookup;
import io.github.tuantha8203.ecommerce.app.IntegrationTest;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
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
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * DoD P28: gửi lại cùng Idempotency-Key không tạo thêm đơn và không trừ kho thêm lần nào.
 * P47: kho trừ bất đồng bộ (saga) → chờ saga xong rồi mới đếm kho; thiếu hàng không còn là request lỗi.
 */
@IntegrationTest
@DisplayName("Idempotency-Key cho POST /orders")
class OrderIdempotencyTest {

    private static final String KEY = "Idempotency-Key";
    private static final String REPLAYED = "Idempotent-Replayed";

    @Autowired
    MockMvc mockMvc;

    @Autowired
    InMemoryProductLookup catalog;

    @Autowired
    JdbcClient jdbc;

    String email;
    Long productId;

    @BeforeEach
    void createProductWithStock() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        email = "idem-" + suffix + "@example.com";
        productId = catalog.add("IDEM-" + suffix.toUpperCase(), "Hang idem", new BigDecimal("100000"));
        jdbc.sql("insert into stock_items (product_id, available) values (:id, 10)")
                .param("id", productId)
                .update();
    }

    @AfterEach
    void cleanUp() {
        jdbc.sql("delete from order_items where product_id = :id")
                .param("id", productId)
                .update();
        jdbc.sql("delete from orders where customer_email = :email")
                .param("email", email)
                .update(); // cascade khoá
        jdbc.sql("delete from order_audit_log where customer_email = :email")
                .param("email", email)
                .update();
        jdbc.sql("delete from stock_items where product_id = :id")
                .param("id", productId)
                .update();
        catalog.remove(productId);
    }

    @Test
    @DisplayName("gửi 5 lần cùng khoá: 1 đơn, 4 lần sau trả lại đúng đơn đó, kho chỉ trừ 1 lần")
    void fiveRetriesCreateExactlyOneOrder() throws Exception {
        String key = UUID.randomUUID().toString();

        MvcResult first = order(key, 2)
                .andExpect(status().isCreated())
                .andExpect(header().doesNotExist(REPLAYED))
                .andReturn();
        Integer orderId = JsonPath.read(first.getResponse().getContentAsString(), "$.id");

        for (int i = 0; i < 4; i++) {
            order(key, 2)
                    .andExpect(status().isCreated())
                    .andExpect(header().string(REPLAYED, "true"))
                    .andExpect(jsonPath("$.id").value(orderId));
        }

        assertThat(countOrders()).isEqualTo(1);
        awaitSagasSettled();
        assertThat(available()).isEqualTo(8);
    }

    @Test
    @DisplayName("5 request cùng khoá đến CÙNG LÚC: vẫn chỉ 1 đơn, tất cả nhận cùng một id")
    void concurrentDuplicatesCreateExactlyOneOrder() throws Exception {
        String key = UUID.randomUUID().toString();
        CountDownLatch start = new CountDownLatch(1);
        List<Future<MvcResult>> results = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(5)) {
            for (int i = 0; i < 5; i++) {
                results.add(pool.submit(() -> {
                    start.await();
                    return order(key, 2).andReturn();
                }));
            }
            start.countDown();
        }

        Set<Integer> statuses = new HashSet<>();
        Set<Integer> orderIds = new HashSet<>();
        for (Future<MvcResult> result : results) {
            statuses.add(result.get().getResponse().getStatus());
            orderIds.add(JsonPath.read(result.get().getResponse().getContentAsString(), "$.id"));
        }
        assertThat(statuses).containsExactly(201);
        assertThat(orderIds).hasSize(1);
        assertThat(countOrders()).isEqualTo(1);
        awaitSagasSettled();
        assertThat(available()).isEqualTo(8);
    }

    @Test
    @DisplayName("cùng khoá nhưng khác nội dung: 422, không tạo đơn thứ hai")
    void sameKeyDifferentBodyIsRejected() throws Exception {
        String key = UUID.randomUUID().toString();
        order(key, 2).andExpect(status().isCreated());

        order(key, 3)
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.title").value("Idempotency-Key đã dùng cho request khác"));

        assertThat(countOrders()).isEqualTo(1);
    }

    @Test
    @DisplayName("khác khoá: hai đơn khác nhau")
    void differentKeysCreateSeparateOrders() throws Exception {
        order(UUID.randomUUID().toString(), 2).andExpect(status().isCreated());
        order(UUID.randomUUID().toString(), 2).andExpect(status().isCreated());

        assertThat(countOrders()).isEqualTo(2);
        awaitSagasSettled();
        assertThat(available()).isEqualTo(6);
    }

    @Test
    @DisplayName("khoá sai định dạng: 400")
    void invalidKeyIsRejected() throws Exception {
        order("khong hop le!", 1)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Idempotency-Key không hợp lệ"));

        assertThat(countOrders()).isZero();
    }

    @Test
    @DisplayName(
            "thiếu hàng (P47): khoá gắn với đơn bị huỷ; gửi lại cùng khoá → trả lại đơn đó; mua lại phải dùng khoá mới")
    void outOfStockOrderKeepsItsKey() throws Exception {
        String key = UUID.randomUUID().toString();
        jdbc.sql("update stock_items set available = 1 where product_id = :id")
                .param("id", productId)
                .update();

        MvcResult first = order(key, 2).andExpect(status().isCreated()).andReturn();
        Integer orderId = JsonPath.read(first.getResponse().getContentAsString(), "$.id");
        awaitSagaState(jdbc, orderId.longValue(), "CANCELLED");

        jdbc.sql("update stock_items set available = 5 where product_id = :id")
                .param("id", productId)
                .update();
        order(key, 2) // cùng khoá → cùng kết quả: KHÔNG tạo đơn mới dù giờ đã đủ hàng
                .andExpect(status().isCreated())
                .andExpect(header().string(REPLAYED, "true"))
                .andExpect(jsonPath("$.id").value(orderId));
        assertThat(countOrders()).isEqualTo(1);

        order(UUID.randomUUID().toString(), 2).andExpect(status().isCreated()); // khoá mới → đơn mới
        awaitSagasSettled();
        assertThat(countOrders()).isEqualTo(2);
        assertThat(available()).isEqualTo(3);
    }

    private ResultActions order(String key, int quantity) throws Exception {
        MockHttpServletRequestBuilder request = post("/api/v1/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"customerEmail\":\"%s\",\"items\":[{\"productId\":%d,\"quantity\":%d}]}"
                        .formatted(email, productId, quantity));
        if (key != null) {
            request.header(KEY, key);
        }
        return mockMvc.perform(request);
    }

    /** P47: chờ inventory trả lời hết các đơn của khách này rồi mới đếm kho. */
    private void awaitSagasSettled() {
        await().atMost(SagaAwait.TIMEOUT)
                .untilAsserted(() -> assertThat(jdbc.sql("""
                    select count(*) from checkout_saga s join orders o on o.id = s.order_id
                    where o.customer_email = :email and s.state = 'RESERVING_STOCK'
                    """)
                                .param("email", email)
                                .query(Long.class)
                                .single())
                        .isZero());
    }

    private long countOrders() {
        return jdbc.sql("select count(*) from orders where customer_email = :email")
                .param("email", email)
                .query(Long.class)
                .single();
    }

    private int available() {
        return jdbc.sql("select available from stock_items where product_id = :id")
                .param("id", productId)
                .query(Integer.class)
                .single();
    }
}
