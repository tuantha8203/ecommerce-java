package io.github.tuantha8203.ecommerce.app.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.data.mongodb.core.query.Criteria.where;
import static org.springframework.data.mongodb.core.query.Query.query;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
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
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.test.web.servlet.MockMvc;

/**
 * 25 sản phẩm trong một danh mục riêng, giá 1.000, 2.000, …, 25.000. Mọi request đều lọc theo danh mục đó.
 */
@IntegrationTest
@DisplayName("Phân trang sản phẩm")
class ProductPaginationTest {

    private static final int TOTAL = 25;

    @Autowired
    MockMvc mockMvc;

    @Autowired
    CategoryDocumentRepository categories;

    @Autowired
    ProductDocumentRepository products;

    @Autowired
    MongoSequenceGenerator sequences;

    @Autowired
    MongoTemplate mongo;

    Long categoryId;

    @BeforeEach
    void createProducts() {
        String suffix = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        CategoryDocument category = categories.save(
                new CategoryDocument(sequences.next("categories"), "pg-" + suffix.toLowerCase(), "Paging test"));
        categoryId = category.id();
        List<ProductDocument> batch = new ArrayList<>();
        for (int i = 1; i <= TOTAL; i++) {
            batch.add(new ProductDocument(
                    sequences.next("products"),
                    "PG-" + suffix + "-" + i,
                    "San pham " + i,
                    null,
                    BigDecimal.valueOf(1000L * i),
                    CategoryRef.of(category),
                    Map.of(),
                    Instant.now()));
        }
        products.insert(batch);
    }

    @AfterEach
    void cleanUp() {
        mongo.remove(query(where("category.id").is(categoryId)), ProductDocument.class);
        categories.deleteById(categoryId);
    }

    @Test
    @DisplayName("offset trang đầu: 10 sản phẩm, tổng 25, 3 trang")
    void firstOffsetPage() throws Exception {
        mockMvc.perform(get("/api/v1/products")
                        .param("categoryId", categoryId.toString())
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(10))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.totalElements").value(TOTAL))
                .andExpect(jsonPath("$.totalPages").value(3));
    }

    @Test
    @DisplayName("offset trang cuối: chỉ còn 5 sản phẩm")
    void lastOffsetPage() throws Exception {
        mockMvc.perform(get("/api/v1/products")
                        .param("categoryId", categoryId.toString())
                        .param("size", "10")
                        .param("page", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(5));
    }

    @Test
    @DisplayName("keyset: đi theo nextCursor qua đủ 25 sản phẩm, không trùng, đúng thứ tự, hết thì cursor null")
    void scrollVisitsEveryProductOnce() throws Exception {
        List<Long> ids = new ArrayList<>();
        Number cursor = null;
        int pages = 0;
        do {
            String url = "/api/v1/products/scroll?size=10&categoryId=" + categoryId
                    + (cursor == null ? "" : "&after=" + cursor);
            String json = mockMvc.perform(get(url))
                    .andExpect(status().isOk())
                    .andReturn()
                    .getResponse()
                    .getContentAsString();
            List<Number> pageIds = JsonPath.read(json, "$.items[*].id");
            pageIds.forEach(id -> ids.add(id.longValue()));
            cursor = JsonPath.read(json, "$.nextCursor");
            pages++;
        } while (cursor != null);

        assertThat(pages).isEqualTo(3);
        assertThat(ids).hasSize(TOTAL).doesNotHaveDuplicates().isSorted();
    }

    @Test
    @DisplayName("lọc theo khoảng giá 5.000–9.000: đúng 5 sản phẩm")
    void filterByPriceRange() throws Exception {
        mockMvc.perform(get("/api/v1/products")
                        .param("categoryId", categoryId.toString())
                        .param("minPrice", "5000")
                        .param("maxPrice", "9000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(5))
                .andExpect(jsonPath("$.items[0].price").value(5000));
    }

    @Test
    @DisplayName("size = 101 → 400, lỗi ở trường size")
    void rejectsTooLargePageSize() throws Exception {
        mockMvc.perform(get("/api/v1/products").param("size", "101"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("size"));
    }
}
