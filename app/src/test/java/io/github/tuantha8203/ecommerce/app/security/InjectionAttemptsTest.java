package io.github.tuantha8203.ecommerce.app.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.tuantha8203.ecommerce.app.InMemoryProductLookup;
import io.github.tuantha8203.ecommerce.app.IntegrationTest;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Tấn công thật vào các chỗ dựng query từ input. Code vốn đã an toàn (tham số có kiểu, tham số có tên);
 * các test này giữ cho nó LUÔN an toàn khi có người sửa code sau này (ví dụ đổi sang nối chuỗi).
 * P40: các thử NoSQL trên /api/v1/products đã sang catalog-service (InjectionAttemptsTest của catalog-service).
 */
@IntegrationTest
@DisplayName("Thử injection (OWASP A03)")
class InjectionAttemptsTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    InMemoryProductLookup catalog;

    Long productId;

    @BeforeEach
    void createProduct() {
        String suffix = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        productId = catalog.add("INJ-" + suffix, "San pham injection", new BigDecimal("120000"));
    }

    @AfterEach
    void deleteProduct() {
        catalog.remove(productId);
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
