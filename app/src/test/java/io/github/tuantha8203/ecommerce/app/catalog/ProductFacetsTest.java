package io.github.tuantha8203.ecommerce.app.catalog;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.data.mongodb.core.query.Criteria.where;
import static org.springframework.data.mongodb.core.query.Query.query;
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
import io.github.tuantha8203.ecommerce.app.catalog.mongo.ReviewDocument;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.ReviewDocumentRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Danh mục riêng với 6 sản phẩm, tính tay được mọi con số:
 * P1 brand A    50.000  đánh giá [5]          (khoảng 0–100k)
 * P2 brand A   150.000  đánh giá [4, 2]       (100k–500k)
 * P3 brand B   600.000  đánh giá [3, 3, 3]    (500k–1M)
 * P4 brand B 2.000.000  –                     (1M–5M)
 * P5 brand C 9.000.000  –                     (≥ 5M)
 * P6 (không)   200.000  –                     (100k–500k)
 * Trung bình có trọng số = (5 + 4 + 2 + 3 + 3 + 3) / 6 = 3,33
 * (trung bình của các trung bình = (5 + 3 + 3) / 3 = 3,67 — SAI cho facets)
 */
@IntegrationTest
@DisplayName("Facets sản phẩm")
class ProductFacetsTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    CategoryDocumentRepository categories;

    @Autowired
    ProductDocumentRepository products;

    @Autowired
    ReviewDocumentRepository reviews;

    @Autowired
    MongoSequenceGenerator sequences;

    @Autowired
    MongoTemplate mongo;

    Long categoryId;
    Long p3;
    String suffix;
    final List<Long> productIds = new ArrayList<>();

    @BeforeEach
    void createCatalog() {
        suffix = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        CategoryDocument category = categories.save(
                new CategoryDocument(sequences.next("categories"), "fc-" + suffix.toLowerCase(), "Facet test"));
        categoryId = category.id();

        Long p1 = product(category, 1, "A", "50000");
        Long p2 = product(category, 2, "A", "150000");
        p3 = product(category, 3, "B", "600000");
        product(category, 4, "B", "2000000");
        product(category, 5, "C", "9000000");
        product(category, 6, null, "200000");

        review(p1, 5);
        review(p2, 4);
        review(p2, 2);
        review(p3, 3);
        review(p3, 3);
        review(p3, 3);
    }

    @AfterEach
    void cleanUp() {
        mongo.remove(query(where("productId").in(productIds)), ReviewDocument.class);
        mongo.remove(query(where("category.id").is(categoryId)), ProductDocument.class);
        categories.deleteById(categoryId);
    }

    @Test
    @DisplayName("facets đếm đúng theo danh mục, thương hiệu, khoảng giá, trung bình có trọng số")
    void facetsMatchHandComputedNumbers() throws Exception {
        rebuildRatings();

        mockMvc.perform(get("/api/v1/products/facets").param("categoryId", categoryId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(6))
                .andExpect(jsonPath("$.categories[0].id").value(categoryId))
                .andExpect(jsonPath("$.categories[0].count").value(6))
                .andExpect(jsonPath("$.brands[?(@.brand == 'A')].count").value(contains(2)))
                .andExpect(jsonPath("$.brands[?(@.brand == 'B')].count").value(contains(2)))
                .andExpect(jsonPath("$.brands[?(@.brand == 'C')].count").value(contains(1)))
                .andExpect(
                        jsonPath("$.brands[?(@.brand == '(không rõ)')].count").value(contains(1)))
                .andExpect(jsonPath("$.priceRanges[*].from").value(contains(0, 100000, 500000, 1000000, 5000000)))
                .andExpect(jsonPath("$.priceRanges[*].count").value(contains(1, 2, 1, 1, 1)))
                .andExpect(jsonPath("$.priceRanges[4].to").value(nullValue()))
                .andExpect(jsonPath("$.rating.reviewCount").value(6))
                .andExpect(jsonPath("$.rating.average").value(3.33));
    }

    @Test
    @DisplayName("facets tôn trọng bộ lọc giá: từ 100.000 trở lên còn 5 sản phẩm, 5 đánh giá, trung bình 3,00")
    void facetsRespectFilters() throws Exception {
        rebuildRatings();

        mockMvc.perform(get("/api/v1/products/facets")
                        .param("categoryId", categoryId.toString())
                        .param("minPrice", "100000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(5))
                .andExpect(jsonPath("$.priceRanges[*].count").value(contains(0, 2, 1, 1, 1)))
                .andExpect(jsonPath("$.rating.reviewCount").value(5))
                .andExpect(jsonPath("$.rating.average").value(3.0));
    }

    @Test
    @DisplayName("PUT sản phẩm giữ nguyên điểm đánh giá (save ghi đè cả document)")
    void updatingProductKeepsRating() throws Exception {
        rebuildRatings();
        String body = """
                {"sku":"FC-%s-3","name":"San pham 3 moi","price":650000,"categoryId":%d,"brand":"B"}
                """.formatted(suffix, categoryId);

        mockMvc.perform(put("/api/v1/products/" + p3)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/products/" + p3))
                .andExpect(jsonPath("$.price").value(650000))
                .andExpect(jsonPath("$.rating.count").value(3))
                .andExpect(jsonPath("$.rating.average").value(3.0));
    }

    private void rebuildRatings() throws Exception {
        mockMvc.perform(post("/api/v1/admin/catalog/rating-summaries/rebuild"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productsWithRating").value(greaterThanOrEqualTo(3)));
    }

    private Long product(CategoryDocument category, int index, String brand, String price) {
        Long id = products.insert(new ProductDocument(
                        sequences.next("products"),
                        "FC-" + suffix + "-" + index,
                        "San pham " + index,
                        null,
                        new BigDecimal(price),
                        CategoryRef.of(category),
                        Map.of(),
                        Instant.now(),
                        brand,
                        null))
                .id();
        productIds.add(id);
        return id;
    }

    private void review(Long productId, int rating) {
        reviews.insert(new ReviewDocument(sequences.next("reviews"), productId, rating, "test", Instant.now()));
    }
}
