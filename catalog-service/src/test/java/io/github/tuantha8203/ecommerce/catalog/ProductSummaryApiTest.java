package io.github.tuantha8203.ecommerce.catalog;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.tuantha8203.ecommerce.catalog.mongo.CategoryDocument;
import io.github.tuantha8203.ecommerce.catalog.mongo.CategoryDocumentRepository;
import io.github.tuantha8203.ecommerce.catalog.mongo.CategoryRef;
import io.github.tuantha8203.ecommerce.catalog.mongo.MongoSequenceGenerator;
import io.github.tuantha8203.ecommerce.catalog.mongo.ProductDocument;
import io.github.tuantha8203.ecommerce.catalog.mongo.ProductDocumentRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.LongStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@IntegrationTest
@DisplayName("API summaries cho service khác (P40)")
class ProductSummaryApiTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    ProductDocumentRepository products;

    @Autowired
    CategoryDocumentRepository categories;

    @Autowired
    MongoSequenceGenerator sequences;

    @Test
    @DisplayName("Trả đúng sản phẩm tồn tại, sắp theo id, bỏ qua id không có; không cần đăng nhập")
    void returnsExistingProductsSortedById() throws Exception {
        CategoryDocument category = categories.save(new CategoryDocument(1L, "ao", "Áo"));
        Long first = insert("SUMMARY-A", "199000", category);
        Long second = insert("SUMMARY-B", "250000", category);

        mvc.perform(get("/api/v1/products/summaries")
                        .param("ids", second + ",999999," + first)
                        .with(anonymous()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(first))
                .andExpect(jsonPath("$[0].sku").value("SUMMARY-A"))
                .andExpect(jsonPath("$[0].name").value("SP SUMMARY-A"))
                .andExpect(jsonPath("$[0].price").value(199000))
                .andExpect(jsonPath("$[1].id").value(second));
    }

    @Test
    @DisplayName("Quá 100 id trong một lần → 400 Problem Details")
    void tooManyIdsReturns400() throws Exception {
        String ids = LongStream.rangeClosed(1, ProductSummaryController.MAX_IDS + 1)
                .mapToObj(Long::toString)
                .collect(Collectors.joining(","));

        mvc.perform(get("/api/v1/products/summaries").param("ids", ids))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    @DisplayName("Thiếu tham số ids → 400")
    void missingIdsReturns400() throws Exception {
        mvc.perform(get("/api/v1/products/summaries")).andExpect(status().isBadRequest());
    }

    private Long insert(String sku, String price, CategoryDocument category) {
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
}
