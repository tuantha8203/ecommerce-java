package io.github.tuantha8203.ecommerce.app.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.tuantha8203.ecommerce.app.IntegrationTest;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.CategoryDocumentRepository;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.CategoryRef;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.MongoSequenceGenerator;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.ProductDocument;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.ProductDocumentRepository;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Tấn công thật vào các chỗ dựng query từ input. Code vốn đã an toàn (tham số có kiểu, Criteria, tham số có tên);
 * các test này giữ cho nó LUÔN an toàn khi có người sửa code sau này (ví dụ đổi sang nối chuỗi, $where, Document.parse).
 */
@IntegrationTest
@DisplayName("Thử injection (OWASP A03)")
class InjectionAttemptsTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ProductDocumentRepository products;

    @Autowired
    CategoryDocumentRepository categories;

    @Autowired
    MongoSequenceGenerator sequences;

    Long productId;
    String sku;
    String brand;

    @BeforeEach
    void createProduct() {
        String suffix = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        sku = "INJ-" + suffix;
        brand = "P38-BRAND-" + suffix;
        productId = products.insert(new ProductDocument(
                        sequences.next("products"),
                        sku,
                        "San pham injection",
                        null,
                        new BigDecimal("120000"),
                        CategoryRef.of(categories.findBySlug("ao").orElseThrow()),
                        Map.of(),
                        Instant.now(),
                        brand,
                        null))
                .id();
    }

    @AfterEach
    void deleteProduct() {
        products.deleteById(productId);
    }

    @Test
    @DisplayName("NoSQL: ?brand={\"$ne\":null} chỉ là một chuỗi lạ, khớp 0 sản phẩm (không phải 'mọi brand khác null')")
    void operatorInStringFilterIsJustAString() throws Exception {
        mockMvc.perform(get("/api/v1/products").param("brand", brand).param("size", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$..sku", hasItem(sku)));

        mockMvc.perform(get("/api/v1/products").param("brand", "{\"$ne\":null}").param("size", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$..sku").isEmpty());
    }

    @Test
    @DisplayName("NoSQL: toán tử trong tham số kiểu số (categoryId, page) → 400, không bao giờ tới MongoDB")
    void operatorInTypedParamIsRejected() throws Exception {
        mockMvc.perform(get("/api/v1/products").param("categoryId", "{\"$gt\":0}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/products").param("page", "{\"$gt\":0}")).andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("NoSQL: $where trong từ khoá tìm kiếm chỉ là chữ, không chạy JavaScript (không 'ngủ' 5 giây)")
    void whereInSearchIsJustText() throws Exception {
        long start = System.nanoTime();
        mockMvc.perform(get("/api/v1/products/search").param("q", "{\"$where\":\"sleep(5000)\"}"))
                .andExpect(status().isOk());
        assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(Duration.ofSeconds(2));
    }

    @Test
    @DisplayName("SQL: Idempotency-Key chứa ' OR '1'='1 → 400 trước khi chạm database")
    void sqlInjectionInIdempotencyKeyIsRejected() throws Exception {
        mockMvc.perform(post("/api/v1/orders")
                        .header("Idempotency-Key", "x' OR '1'='1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"customerEmail\":\"inj@example.com\",\"items\":[{\"productId\":%d,\"quantity\":1}]}"
                                .formatted(productId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Idempotency-Key không hợp lệ"));
    }
}
