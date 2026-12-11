package io.github.tuantha8203.ecommerce.app.catalog;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.data.mongodb.core.query.Criteria.where;
import static org.springframework.data.mongodb.core.query.Query.query;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.test.web.servlet.MockMvc;

/**
 * 4 sản phẩm trong danh mục riêng; mọi request lọc theo danh mục này để không lẫn dữ liệu của test khác.
 * Sản phẩm được tạo qua repository: callback tự điền search.* như khi tạo qua API.
 */
@IntegrationTest
@DisplayName("Tìm kiếm sản phẩm")
class ProductSearchTest {

    private static final String SEARCH = "/api/v1/products/search";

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

    CategoryDocument category;
    String suffix;
    int shirt;
    int shorts;
    int phone;
    int phoneCase;

    @BeforeEach
    void createProducts() {
        suffix = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        category = categories.save(
                new CategoryDocument(sequences.next("categories"), "sr-" + suffix.toLowerCase(), "Search test"));
        shirt = product(1, "Áo thun nam cổ tròn", "Cotton 100%");
        shorts = product(2, "Quần short nam", "Mặc cùng áo thun rất hợp");
        phone = product(3, "Điện thoại X1", "Màn hình 6.1 inch");
        phoneCase = product(4, "Ốp lưng điện thoại", "Dành cho điện thoại X1");
    }

    @AfterEach
    void cleanUp() {
        mongo.remove(query(where("category.id").is(category.id())), ProductDocument.class);
        categories.deleteById(category.id());
    }

    @Test
    @DisplayName("khớp ở tên (×10) xếp trên khớp ở mô tả (×2)")
    void nameMatchRanksAboveDescriptionMatch() throws Exception {
        mockMvc.perform(get(SEARCH)
                        .param("q", "áo thun")
                        .param("categoryId", category.id().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.query").value("ao thun"))
                .andExpect(jsonPath("$.items[*].product.id").value(contains(shirt, shorts)));
    }

    @Test
    @DisplayName("gõ không dấu \"dien\" vẫn tìm được \"Điện\" (đ → d)")
    void searchWithoutDiacriticsFindsDStroke() throws Exception {
        mockMvc.perform(get(SEARCH)
                        .param("q", "dien")
                        .param("categoryId", category.id().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].product.id").value(containsInAnyOrder(phone, phoneCase)));
    }

    @Test
    @DisplayName("chữ hoa có dấu cho cùng kết quả")
    void upperCaseWithDiacriticsGivesSameResults() throws Exception {
        mockMvc.perform(get(SEARCH)
                        .param("q", "ĐIỆN THOẠI")
                        .param("categoryId", category.id().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.query").value("dien thoai"))
                .andExpect(jsonPath("$.items[*].product.id").value(containsInAnyOrder(phone, phoneCase)));
    }

    @Test
    @DisplayName("cụm từ trong ngoặc kép chỉ khớp khi các từ đứng liền nhau đúng thứ tự")
    void quotedPhraseMatchesExactSequence() throws Exception {
        mockMvc.perform(get(SEARCH)
                        .param("q", "\"thun nam\"")
                        .param("categoryId", category.id().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].product.id").value(contains(shirt)));
    }

    @Test
    @DisplayName("thiếu từ khoá → 400, lỗi ở trường q")
    void blankQueryIsRejected() throws Exception {
        mockMvc.perform(get(SEARCH).param("q", " "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("q"));
    }

    private int product(int index, String name, String description) {
        return products.insert(new ProductDocument(
                        sequences.next("products"),
                        "SR-" + suffix + "-" + index,
                        name,
                        description,
                        new BigDecimal("100000"),
                        CategoryRef.of(category),
                        Map.of(),
                        Instant.now()))
                .id()
                .intValue();
    }
}
