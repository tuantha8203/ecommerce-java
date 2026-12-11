package io.github.tuantha8203.ecommerce.app.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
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
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Quy tắc nghiệp vụ của aggregate, nhìn từ HTTP: 201 kèm tiền tệ, vượt hạn mức → 422.
 */
@IntegrationTest
@DisplayName("Quy tắc nghiệp vụ của đơn hàng qua API")
class OrderRulesApiTest {

    private static final BigDecimal PRICE = new BigDecimal("300000000"); // 300 triệu: 2 cái là vượt hạn mức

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

    String email;
    Long productId;

    @BeforeEach
    void createProduct() {
        String suffix = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        email = "rule-" + suffix.toLowerCase() + "@example.com";
        CategoryDocument category = categories.findBySlug("ao").orElseThrow();
        productId = products.insert(new ProductDocument(
                        sequences.next("products"),
                        "RULE-" + suffix,
                        "Hang dat",
                        null,
                        PRICE,
                        CategoryRef.of(category),
                        Map.of(),
                        Instant.now()))
                .id();
    }

    @AfterEach
    void cleanUp() {
        jdbc.sql("delete from order_items where product_id = :productId")
                .param("productId", productId)
                .update();
        jdbc.sql("delete from orders where customer_email = :email")
                .param("email", email)
                .update();
        jdbc.sql("delete from order_audit_log where customer_email = :email")
                .param("email", email)
                .update();
        products.deleteById(productId);
    }

    @Test
    @DisplayName("đơn hợp lệ: 201, tổng tiền kèm mã tiền tệ")
    void validOrderReturnsTotalWithCurrency() throws Exception {
        mockMvc.perform(post("/api/v1/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(1)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.total").value(300_000_000))
                .andExpect(jsonPath("$.currency").value("VND"));
    }

    @Test
    @DisplayName("vượt hạn mức: 422 Problem Details, không ghi đơn, audit vẫn còn")
    void orderAboveLimitIsRejected() throws Exception {
        mockMvc.perform(post("/api/v1/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(2)))
                .andExpect(status().is(422))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Vi phạm quy tắc nghiệp vụ"))
                .andExpect(jsonPath("$.instance").value("/api/v1/orders"))
                .andExpect(jsonPath("$.detail").value(containsString("500000000 VND")));

        assertThat(jdbc.sql("select count(*) from orders where customer_email = :email")
                        .param("email", email)
                        .query(Long.class)
                        .single())
                .isZero();
        assertThat(jdbc.sql("select count(*) from order_audit_log where customer_email = :email")
                        .param("email", email)
                        .query(Long.class)
                        .single())
                .isEqualTo(1);
    }

    private String body(int quantity) {
        return """
                {"customerEmail":"%s","items":[{"productId":%d,"quantity":%d}]}
                """.formatted(email, productId, quantity);
    }
}
