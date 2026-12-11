package io.github.tuantha8203.ecommerce.app.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.tuantha8203.ecommerce.app.IntegrationTest;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.CategoryDocument;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.CategoryDocumentRepository;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.CategoryRef;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.MongoSequenceGenerator;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.ProductDocument;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.ProductDocumentRepository;
import java.math.BigDecimal;
import java.time.Instant;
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
 */
@IntegrationTest
@DisplayName("Giữ hàng khi đặt hàng đồng thời (mặc định: pessimistic, ADR-003)")
class OrderStockConcurrencyTest {

    private static final int STOCK = 10;
    private static final int BUYERS = 50;

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ProductDocumentRepository products;

    @Autowired
    CategoryDocumentRepository categories;

    @Autowired
    MongoSequenceGenerator sequences;

    @Autowired
    JdbcClient jdbc;

    String emailPrefix;
    Long productId;

    @BeforeEach
    void createProductWithStock() {
        String suffix = UUID.randomUUID().toString().substring(0, 8).toLowerCase();
        emailPrefix = "stock-" + suffix + "-";
        CategoryDocument category = categories.findBySlug("ao").orElseThrow();
        productId = products.insert(new ProductDocument(
                        sequences.next("products"),
                        "STK-" + suffix.toUpperCase(),
                        "Hang hiem",
                        null,
                        new BigDecimal("100000"),
                        CategoryRef.of(category),
                        Map.of(),
                        Instant.now()))
                .id();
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
        products.deleteById(productId);
    }

    @Test
    @DisplayName("50 người cùng mua 1 cái, kho có 10: đúng 10 đơn thành công, 40 bị từ chối, không bán quá")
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
        assertThat(statuses).filteredOn(s -> s == 201).hasSize(STOCK);
        assertThat(statuses).filteredOn(s -> s == 409).hasSize(BUYERS - STOCK);

        Map<String, Object> stock = jdbc.sql(
                        "select available, reserved, version from stock_items where product_id = :id")
                .param("id", productId)
                .query()
                .singleRow();
        assertThat(stock)
                .containsEntry("available", 0)
                .containsEntry("reserved", STOCK)
                .containsEntry("version", 10L);
        assertThat(jdbc.sql("select count(*) from order_items where product_id = :id")
                        .param("id", productId)
                        .query(Long.class)
                        .single())
                .isEqualTo(STOCK);
    }

    @Test
    @DisplayName("mua nhiều hơn số còn: 409 Không đủ hàng, không có đơn, tồn kho không đổi")
    void orderingMoreThanAvailableIsRejected() throws Exception {
        jdbc.sql("update stock_items set available = 1 where product_id = :id")
                .param("id", productId)
                .update();

        order(emailPrefix + "x@example.com", 2)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Không đủ hàng"))
                .andExpect(jsonPath("$.detail").value("Sản phẩm id = %d chỉ còn 1, không đủ 2".formatted(productId)));

        assertThat(jdbc.sql("select available from stock_items where product_id = :id")
                        .param("id", productId)
                        .query(Integer.class)
                        .single())
                .isEqualTo(1);
        assertThat(jdbc.sql("select count(*) from order_items where product_id = :id")
                        .param("id", productId)
                        .query(Long.class)
                        .single())
                .isZero();
    }

    private ResultActions order(String email, int quantity) throws Exception {
        return mockMvc.perform(
                post("/api/v1/orders").contentType(MediaType.APPLICATION_JSON).content("""
                    {"customerEmail":"%s","items":[{"productId":%d,"quantity":%d}]}
                    """.formatted(
                                email, productId, quantity)));
    }
}
