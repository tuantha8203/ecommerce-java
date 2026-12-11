package io.github.tuantha8203.ecommerce.app.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
import io.micrometer.core.instrument.MeterRegistry;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Cache-aside qua HTTP, với Redis thật (Testcontainers). Counter dùng chung cả context nên đo bằng hiệu số.
 */
@IntegrationTest
@DisplayName("Cache-aside chi tiết sản phẩm (Redis)")
class ProductCacheTest {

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

    @Autowired
    MeterRegistry meters;

    Long productId;
    Long categoryId;
    String sku;

    @BeforeEach
    void createProduct() {
        sku = "CACHE-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        CategoryDocument category = categories.findBySlug("ao").orElseThrow();
        categoryId = category.id();
        productId = products.insert(new ProductDocument(
                        sequences.next("products"),
                        sku,
                        "Ao cache",
                        null,
                        new BigDecimal("100000"),
                        CategoryRef.of(category),
                        Map.of(),
                        Instant.now()))
                .id();
    }

    @AfterEach
    void cleanUp() {
        products.deleteById(productId);
        redis.delete(ProductCache.key(productId));
    }

    @Test
    @DisplayName("đọc lần 2 lấy từ Redis: đúng 1 miss rồi 1 hit; key có TTL ~10 phút")
    void secondReadIsServedFromCache() throws Exception {
        double hitsBefore = count("hit");
        double missesBefore = count("miss");

        getProduct().andExpect(status().isOk());
        getProduct().andExpect(status().isOk()).andExpect(jsonPath("$.sku").value(sku));

        assertThat(count("miss") - missesBefore).isEqualTo(1);
        assertThat(count("hit") - hitsBefore).isEqualTo(1);
        assertThat(redis.getExpire(ProductCache.key(productId))).isBetween(1L, 11 * 60L);
    }

    @Test
    @DisplayName("sửa giá xong đọc lại thấy giá mới (cache đã bị xoá)")
    void updatedPriceIsVisibleImmediately() throws Exception {
        getProduct().andExpect(jsonPath("$.price").value(100000)); // nạp bản giá cũ vào cache

        mockMvc.perform(put("/api/v1/products/{id}", productId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {"sku":"%s","name":"Ao cache","price":120000,"categoryId":%d}
                            """.formatted(sku, categoryId)))
                .andExpect(status().isOk());

        getProduct().andExpect(jsonPath("$.price").value(120000));
    }

    @Test
    @DisplayName("xoá sản phẩm thì xoá luôn cache: đọc lại là 404, không phải bản cũ")
    void deleteEvictsCache() throws Exception {
        getProduct().andExpect(status().isOk());
        assertThat(redis.hasKey(ProductCache.key(productId))).isTrue();

        mockMvc.perform(delete("/api/v1/products/{id}", productId)).andExpect(status().isNoContent());

        assertThat(redis.hasKey(ProductCache.key(productId))).isFalse();
        getProduct().andExpect(status().isNotFound());
    }

    private ResultActions getProduct() throws Exception {
        return mockMvc.perform(get("/api/v1/products/{id}", productId));
    }

    private double count(String result) {
        return meters.counter(ProductCache.METRIC, "result", result).count();
    }
}
