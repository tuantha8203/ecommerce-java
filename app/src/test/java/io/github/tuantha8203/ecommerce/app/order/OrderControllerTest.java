package io.github.tuantha8203.ecommerce.app.order;

import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@IntegrationTest
@Transactional
@DisplayName("OrderController")
class OrderControllerTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ProductDocumentRepository products;

    @Autowired
    CategoryDocumentRepository categories;

    @Autowired
    MongoSequenceGenerator sequences;

    Long productId;

    @BeforeEach
    void createProduct() {
        String suffix = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        CategoryDocument category = categories.findBySlug("ao").orElseThrow();
        productId = products.insert(new ProductDocument(
                        sequences.next("products"),
                        "OC-" + suffix,
                        "Ao test",
                        null,
                        new BigDecimal("150000"),
                        CategoryRef.of(category),
                        Map.of(),
                        Instant.now()))
                .id();
    }

    /**
     * Đơn hàng (PostgreSQL) rollback theo test, nhưng sản phẩm (MongoDB) thì không: phải tự xoá.
     */
    @AfterEach
    void deleteProduct() {
        products.deleteById(productId);
    }

    @Test
    @DisplayName("POST hợp lệ → 201, Location, tổng tiền đúng")
    void createReturns201() throws Exception {
        String body = """
                {"customerEmail":"khach@example.com","items":[{"productId":%d,"quantity":2}]}
                """.formatted(productId);

        mockMvc.perform(post("/api/v1/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", matchesPattern(".*/api/v1/orders/\\d+")))
                .andExpect(jsonPath("$.total").value(300000))
                .andExpect(jsonPath("$.items[0].sku").exists())
                .andExpect(jsonPath("$.items[0].lineTotal").value(300000));
    }

    @Test
    @DisplayName("GET đơn không tồn tại → 404 Problem Details")
    void getMissingReturns404() throws Exception {
        mockMvc.perform(get("/api/v1/orders/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Không tìm thấy đơn hàng có id = 999999"));
    }

    @Test
    @DisplayName("GET danh sách theo email → 200, mới nhất trước, có dòng hàng")
    void listReturnsRecentOrders() throws Exception {
        String email = "list-" + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
        String body = """
                {"customerEmail":"%s","items":[{"productId":%d,"quantity":1}]}
                """.formatted(email, productId);
        for (int i = 0; i < 3; i++) {
            mockMvc.perform(post("/api/v1/orders")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isCreated());
        }

        mockMvc.perform(get("/api/v1/orders").param("customerEmail", email).param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].items.length()").value(1));
    }
}
