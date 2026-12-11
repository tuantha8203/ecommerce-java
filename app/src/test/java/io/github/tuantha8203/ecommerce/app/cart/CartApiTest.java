package io.github.tuantha8203.ecommerce.app.cart;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
import java.time.Duration;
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
import org.springframework.data.redis.connection.DataType;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Giỏ hàng qua HTTP với Redis và MongoDB thật (Testcontainers).
 */
@IntegrationTest
@DisplayName("Giỏ hàng trên Redis")
class CartApiTest {

    private static final String HEADER = CartController.GUEST_CART_HEADER;

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ProductDocumentRepository products;

    @Autowired
    CategoryDocumentRepository categories;

    @Autowired
    MongoSequenceGenerator sequences;

    @Autowired
    StringRedisTemplate redis;

    String customer;
    Long shirt; // 200000
    Long jeans; // 150000

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        customer = UUID.randomUUID().toString();
        CategoryDocument category = categories.findBySlug("ao").orElseThrow();
        shirt = insertProduct("CS-" + suffix, "200000", category);
        jeans = insertProduct("CJ-" + suffix, "150000", category);
    }

    @AfterEach
    void cleanUp() {
        products.deleteAllById(List.of(shirt, jeans));
        redis.delete(CartRepository.key("g:" + customer));
    }

    @Test
    @DisplayName("thêm 2 sản phẩm: giỏ là Redis HASH, tổng tiền và phí ship đúng, TTL 30 ngày")
    void addAndView() throws Exception {
        add(shirt, 2)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.subtotal").value(400000))
                .andExpect(jsonPath("$.shippingFee").value(30000))
                .andExpect(jsonPath("$.total").value(430000));

        add(jeans, 1).andExpect(status().isOk());

        view().andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.totalQuantity").value(3))
                .andExpect(jsonPath("$.subtotal").value(550000))
                .andExpect(jsonPath("$.shippingFee").value(0))
                .andExpect(jsonPath("$.total").value(550000));

        assertThat(redis.type(key())).isEqualTo(DataType.HASH);
        assertThat(redis.opsForHash().entries(key()))
                .containsEntry(shirt.toString(), "2")
                .containsEntry(jeans.toString(), "1");
        assertThat(redis.getExpire(key()))
                .isBetween(
                        Duration.ofDays(30).minusMinutes(1).toSeconds(),
                        Duration.ofDays(30).toSeconds());
    }

    @Test
    @DisplayName("thêm lại cùng sản phẩm thì cộng dồn")
    void addAccumulates() throws Exception {
        add(shirt, 2);
        add(shirt, 3).andExpect(jsonPath("$.items[0].quantity").value(5));
    }

    @Test
    @DisplayName("PUT đặt số lượng; DELETE bỏ sản phẩm; giỏ rỗng thì key biến mất; xoá lần 2 là 404")
    void setQuantityThenRemove() throws Exception {
        add(shirt, 2);

        mockMvc.perform(put("/api/v1/cart/items/{id}", shirt)
                        .header(HEADER, customer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":7}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].quantity").value(7));

        remove(shirt)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(0));
        assertThat(redis.hasKey(key())).isFalse();
        remove(shirt).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("quá 99 cái một sản phẩm: 422, số lượng giữ nguyên")
    void quantityLimitPerItem() throws Exception {
        add(shirt, 99).andExpect(status().isOk());

        add(shirt, 1).andExpect(status().is(422)).andExpect(jsonPath("$.title").value("Vượt giới hạn giỏ hàng"));

        view().andExpect(jsonPath("$.items[0].quantity").value(99));
    }

    @Test
    @DisplayName("sản phẩm không tồn tại: 404 và không tạo giỏ")
    void unknownProductIsRejected() throws Exception {
        add(999_999L, 1).andExpect(status().isNotFound());

        assertThat(redis.hasKey(key())).isFalse();
    }

    @Test
    @DisplayName("thiếu hoặc sai X-Cart-Id: 400")
    void customerIdIsRequired() throws Exception {
        mockMvc.perform(get("/api/v1/cart")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/cart").header(HEADER, "a*b"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Mã giỏ hàng không hợp lệ"));
    }

    @Test
    @DisplayName("hết TTL thì Redis tự xoá giỏ: xem lại là giỏ rỗng")
    void cartExpires() throws Exception {
        add(shirt, 1);
        redis.expire(key(), Duration.ofMillis(300)); // không thể chờ 30 ngày: rút ngắn TTL của chính key này

        Thread.sleep(500);

        view().andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(0))
                .andExpect(jsonPath("$.expiresInSeconds").isEmpty());
        assertThat(redis.hasKey(key())).isFalse();
    }

    @Test
    @DisplayName("mỗi lần ghi gia hạn lại TTL (sliding expiration)")
    void writeRefreshesTtl() throws Exception {
        add(shirt, 1);
        redis.expire(key(), Duration.ofSeconds(60));

        add(shirt, 1);

        assertThat(redis.getExpire(key())).isGreaterThan(Duration.ofDays(29).toSeconds());
    }

    @Test
    @DisplayName("20 request đồng thời, mỗi request +5: đúng 19 thành công, 1 bị chặn ở 99, kết quả 95")
    void concurrentAddsAreAtomic() throws Exception {
        int requests = 20;
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> results = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(requests)) {
            for (int i = 0; i < requests; i++) {
                results.add(pool.submit(() -> {
                    start.await(); // mọi luồng xuất phát cùng lúc
                    return add(shirt, 5).andReturn().getResponse().getStatus();
                }));
            }
            start.countDown();
        }

        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> result : results) {
            statuses.add(result.get());
        }
        assertThat(statuses).filteredOn(s -> s == 200).hasSize(19);
        assertThat(statuses).filteredOn(s -> s == 422).hasSize(1);
        view().andExpect(jsonPath("$.items[0].quantity").value(95));
    }

    private Long insertProduct(String sku, String price, CategoryDocument category) {
        return products.insert(new ProductDocument(
                        sequences.next("products"),
                        sku,
                        "SP " + sku,
                        null,
                        new BigDecimal(price),
                        CategoryRef.of(category),
                        Map.of(),
                        Instant.now()))
                .id();
    }

    private ResultActions add(Long productId, int quantity) throws Exception {
        return mockMvc.perform(post("/api/v1/cart/items")
                .header(HEADER, customer)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"productId\":%d,\"quantity\":%d}".formatted(productId, quantity)));
    }

    private ResultActions remove(Long productId) throws Exception {
        return mockMvc.perform(delete("/api/v1/cart/items/{id}", productId).header(HEADER, customer));
    }

    private ResultActions view() throws Exception {
        return mockMvc.perform(get("/api/v1/cart").header(HEADER, customer));
    }

    private String key() {
        return CartRepository.key("g:" + customer);
    }
}
