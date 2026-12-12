package io.github.tuantha8203.ecommerce.app.order;

import static io.github.tuantha8203.ecommerce.app.order.SagaAwait.awaitStockReserved;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.github.tuantha8203.ecommerce.app.InMemoryProductLookup;
import io.github.tuantha8203.ecommerce.app.IntegrationTest;
import java.math.BigDecimal;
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
 * Vòng đời đơn hàng qua HTTP: bước chuyển hợp lệ, bị chặn, việc kèm theo (kho) và tranh chấp.
 */
@IntegrationTest
@DisplayName("Vòng đời đơn hàng qua API")
class OrderLifecycleApiTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    InMemoryProductLookup catalog;

    @Autowired
    JdbcClient jdbc;

    String email;
    Long tracked; // có khai báo tồn kho: 10 cái
    Long untracked; // không quản lý kho: không có khoá dòng nào, tranh chấp chỉ còn ở bảng orders

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        email = "life-" + suffix + "@example.com";
        tracked = insertProduct("LT-" + suffix.toUpperCase());
        untracked = insertProduct("LU-" + suffix.toUpperCase());
        jdbc.sql("insert into stock_items (product_id, available) values (:id, 10)")
                .param("id", tracked)
                .update();
    }

    @AfterEach
    void cleanUp() {
        jdbc.sql("delete from order_items where product_id in (:ids)")
                .param("ids", List.of(tracked, untracked))
                .update();
        jdbc.sql("delete from orders where customer_email = :email")
                .param("email", email)
                .update();
        jdbc.sql("delete from order_audit_log where customer_email = :email")
                .param("email", email)
                .update();
        jdbc.sql("delete from stock_items where product_id = :id")
                .param("id", tracked)
                .update();
        catalog.removeAll(List.of(tracked, untracked));
    }

    @Test
    @DisplayName("PENDING → PAID → SHIPPED → DELIVERED; giao đi thì hàng đang giữ rời kho")
    void happyPath() throws Exception {
        Long id = createOrder(tracked, 2);
        assertStock(8, 2);

        transition(id, "pay")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"));
        transition(id, "ship")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SHIPPED"));
        assertStock(8, 0);
        transition(id, "deliver")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DELIVERED"));

        mockMvc.perform(get("/api/v1/orders/{id}", id))
                .andExpect(jsonPath("$.status").value("DELIVERED"));
    }

    @Test
    @DisplayName("huỷ đơn PENDING: nhả hàng về kho")
    void cancellingPendingOrderReleasesStock() throws Exception {
        Long id = createOrder(tracked, 2);

        transition(id, "cancel")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        assertStock(10, 0);
    }

    @Test
    @DisplayName("huỷ đơn PAID: cũng nhả hàng về kho")
    void cancellingPaidOrderReleasesStock() throws Exception {
        Long id = createOrder(tracked, 3);
        transition(id, "pay").andExpect(status().isOk());

        transition(id, "cancel")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        assertStock(10, 0);
    }

    @Test
    @DisplayName("bước chuyển sai: 409, trạng thái và kho không đổi")
    void illegalTransitionsAreRejected() throws Exception {
        Long id = createOrder(tracked, 1);

        transition(id, "ship")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Không thể chuyển trạng thái đơn hàng"))
                .andExpect(jsonPath("$.detail")
                        .value("Đơn #%d đang ở trạng thái PENDING, không thể chuyển sang SHIPPED".formatted(id)));
        transition(id, "deliver").andExpect(status().isConflict());
        transition(id, "pay").andExpect(status().isOk());
        transition(id, "pay").andExpect(status().isConflict());
        transition(id, "ship").andExpect(status().isOk());
        transition(id, "cancel").andExpect(status().isConflict()); // đã giao đi: không huỷ được

        mockMvc.perform(get("/api/v1/orders/{id}", id))
                .andExpect(jsonPath("$.status").value("SHIPPED"));
        assertStock(9, 0);
    }

    @Test
    @DisplayName("10 thao tác huỷ/giao cùng lúc trên một đơn PAID: đúng 1 thắng, 9 nhận 409")
    void concurrentCancelAndShipOnlyOneWins() throws Exception {
        Long id = createOrder(untracked, 1);
        transition(id, "pay").andExpect(status().isOk());

        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> results = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(10)) {
            for (int i = 0; i < 10; i++) {
                String action = i % 2 == 0 ? "cancel" : "ship";
                results.add(pool.submit(() -> {
                    start.await();
                    return transition(id, action).andReturn().getResponse().getStatus();
                }));
            }
            start.countDown();
        }

        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> result : results) {
            statuses.add(result.get());
        }
        assertThat(statuses).filteredOn(s -> s == 200).hasSize(1);
        assertThat(statuses).filteredOn(s -> s == 409).hasSize(9);

        Map<String, Object> row = jdbc.sql("select status, version from orders where id = :id")
                .param("id", id)
                .query()
                .singleRow();
        assertThat(row.get("status")).isIn("CANCELLED", "SHIPPED");
        assertThat(row).containsEntry("version", 2L); // tạo (0) → pay (1) → đúng MỘT bước nữa (2)
    }

    @Test
    @DisplayName("saga còn chờ kho (RESERVING_STOCK): huỷ đơn → 409, kho không đổi")
    void actionsAreBlockedWhileCheckoutIsInProgress() throws Exception {
        Long id = createOrder(tracked, 2);
        // Giả lập "inventory chưa trả lời": đưa saga về bước đang chờ.
        jdbc.sql("update checkout_saga set state = 'RESERVING_STOCK' where order_id = :id")
                .param("id", id)
                .update();

        transition(id, "cancel")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Checkout in progress"))
                .andExpect(jsonPath("$.orderId").value(id));
        transition(id, "pay").andExpect(status().isConflict());

        mockMvc.perform(get("/api/v1/orders/{id}", id))
                .andExpect(jsonPath("$.status").value("PENDING"));
        assertStock(8, 2);
    }

    @Test
    @DisplayName("đơn không tồn tại: 404")
    void unknownOrderIsNotFound() throws Exception {
        transition(999_999_999L, "pay").andExpect(status().isNotFound());
    }

    private Long insertProduct(String sku) {
        return catalog.add(sku, "SP " + sku, new BigDecimal("100000"));
    }

    /** P47: đặt đơn chỉ mở saga → chờ inventory giữ hàng xong rồi mới trả id (pay/ship/cancel mới hợp lệ). */
    private Long createOrder(Long productId, int quantity) throws Exception {
        String body = mockMvc.perform(post("/api/v1/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"customerEmail\":\"%s\",\"items\":[{\"productId\":%d,\"quantity\":%d}]}"
                                .formatted(email, productId, quantity)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        Long id = ((Number) JsonPath.read(body, "$.id")).longValue();
        awaitStockReserved(jdbc, id);
        return id;
    }

    private ResultActions transition(Long id, String action) throws Exception {
        return mockMvc.perform(post("/api/v1/orders/{id}/{action}", id, action));
    }

    private void assertStock(int available, int reserved) {
        Map<String, Object> stock = jdbc.sql("select available, reserved from stock_items where product_id = :id")
                .param("id", tracked)
                .query()
                .singleRow();
        assertThat(stock).containsEntry("available", available).containsEntry("reserved", reserved);
    }
}
