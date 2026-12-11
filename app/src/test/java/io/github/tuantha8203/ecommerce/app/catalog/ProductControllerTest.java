package io.github.tuantha8203.ecommerce.app.catalog;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.data.mongodb.core.query.Criteria.where;
import static org.springframework.data.mongodb.core.query.Query.query;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.tuantha8203.ecommerce.app.IntegrationTest;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.CategoryDocumentRepository;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.ProductDocument;
import java.net.URI;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@IntegrationTest
@DisplayName("ProductController")
class ProductControllerTest {

    private static final String PRODUCTS = "/api/v1/products";
    private static final String INVALID_BODY = """
            {"sku":"ao thun","name":"","price":-5}
            """;

    @Autowired
    MockMvc mockMvc;

    @Autowired
    CategoryDocumentRepository categoryRepository;

    @Autowired
    MongoTemplate mongo;

    Long categoryId;

    @BeforeEach
    void useReferenceCategory() {
        categoryId = categoryRepository.findBySlug("ao").orElseThrow().id();
    }

    /**
     * MongoDB không rollback theo test: xoá mọi sản phẩm class này tạo ra (SKU luôn bắt đầu bằng TEST-).
     */
    @AfterEach
    void cleanUp() {
        mongo.remove(query(where("sku").regex("^TEST-")), ProductDocument.class);
    }

    // ---------- Luồng thành công ----------

    @Test
    @DisplayName("POST tạo sản phẩm → 201, có Location, id và categoryId")
    void createReturns201WithLocation() throws Exception {
        mockMvc.perform(post(PRODUCTS).contentType(MediaType.APPLICATION_JSON).content(body(randomSku(), 150000)))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", matchesPattern(".*/api/v1/products/\\d+")))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.categoryId").value(categoryId));
    }

    @Test
    @DisplayName("GET danh sách → 200, là một trang có items")
    void listReturns200() throws Exception {
        createProduct();

        mockMvc.perform(get(PRODUCTS))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isArray())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20));
    }

    @Test
    @DisplayName("GET theo id tồn tại → 200")
    void getExistingReturns200() throws Exception {
        URI location = createProduct();

        mockMvc.perform(get(location))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.price").value(150000));
    }

    @Test
    @DisplayName("PUT sản phẩm tồn tại → 200 với dữ liệu mới")
    void updateExistingReturns200() throws Exception {
        String sku = randomSku();
        URI location = createProduct(sku);

        mockMvc.perform(put(location).contentType(MediaType.APPLICATION_JSON).content(body(sku, 199000)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.price").value(199000));
    }

    @Test
    @DisplayName("DELETE sản phẩm tồn tại → 204, sau đó GET → 404")
    void deleteExistingReturns204() throws Exception {
        URI location = createProduct();

        mockMvc.perform(delete(location)).andExpect(status().isNoContent());
        mockMvc.perform(get(location)).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("POST có attributes → GET trả lại đúng attributes, giữ nguyên kiểu dữ liệu")
    void attributesRoundTrip() throws Exception {
        String body = """
                {"sku":"%s","name":"Dien thoai","price":8990000,"categoryId":%d,
                 "attributes":{"ramGb":8,"storageGb":256,"has5g":true,"colors":["Đen","Trắng"]}}
                """.formatted(randomSku(), categoryId);
        String location = mockMvc.perform(
                        post(PRODUCTS).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getHeader("Location");

        mockMvc.perform(get(location))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.attributes.ramGb").value(8))
                .andExpect(jsonPath("$.attributes.has5g").value(true))
                .andExpect(jsonPath("$.attributes.colors[1]").value("Trắng"));
    }

    // ---------- Lỗi ----------

    @Test
    @DisplayName("GET id không tồn tại → 404 Problem Details")
    void getMissingReturns404Problem() throws Exception {
        mockMvc.perform(get(PRODUCTS + "/999999"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Không tìm thấy"))
                .andExpect(jsonPath("$.detail").value("Không tìm thấy sản phẩm có id = 999999"))
                .andExpect(jsonPath("$.instance").value(PRODUCTS + "/999999"));
    }

    @Test
    @DisplayName("PUT id không tồn tại → 404, không tự tạo mới")
    void updateMissingReturns404() throws Exception {
        mockMvc.perform(put(PRODUCTS + "/999999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(randomSku(), 199000)))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("DELETE id không tồn tại → 404")
    void deleteMissingReturns404() throws Exception {
        mockMvc.perform(delete(PRODUCTS + "/999999")).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("POST với categoryId không tồn tại → 404")
    void createWithMissingCategoryReturns404() throws Exception {
        String bodyWithMissingCategory = """
                {"sku":"%s","name":"Ao thun nam","price":150000,"categoryId":999999}
                """.formatted(randomSku());

        mockMvc.perform(post(PRODUCTS).contentType(MediaType.APPLICATION_JSON).content(bodyWithMissingCategory))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Không tìm thấy danh mục có id = 999999"));
    }

    @Test
    @DisplayName("POST trùng SKU → 409, unique constraint của database chặn lại")
    void createDuplicateSkuReturns409() throws Exception {
        String sku = randomSku();
        createProduct(sku);

        mockMvc.perform(post(PRODUCTS).contentType(MediaType.APPLICATION_JSON).content(body(sku, 150000)))
                .andExpect(status().isConflict())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Xung đột dữ liệu"));
    }

    @Test
    @DisplayName("POST dữ liệu sai → 400, danh sách lỗi sắp theo tên trường")
    void createWithInvalidBodyReturns400Problem() throws Exception {
        mockMvc.perform(post(PRODUCTS).contentType(MediaType.APPLICATION_JSON).content(INVALID_BODY))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(header().doesNotExist("Location"))
                .andExpect(jsonPath("$.errors", hasSize(4)))
                .andExpect(jsonPath("$.errors[*].field", containsInAnyOrder("categoryId", "name", "price", "sku")))
                .andExpect(jsonPath("$.errors[0].field").value("categoryId"))
                .andExpect(jsonPath("$.errors[0].message").value("không được để trống"))
                .andExpect(jsonPath("$.errors[0].rejectedValue").doesNotExist());
    }

    @Test
    @DisplayName("PUT dữ liệu sai → 400, kể cả khi id không tồn tại")
    void updateWithInvalidBodyReturns400EvenIfMissing() throws Exception {
        mockMvc.perform(put(PRODUCTS + "/999999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(INVALID_BODY))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST JSON hỏng → 400 Problem Details")
    void createWithMalformedJsonReturns400Problem() throws Exception {
        mockMvc.perform(post(PRODUCTS).contentType(MediaType.APPLICATION_JSON).content("{\"sku\":"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Không đọc được request"));
    }

    @Test
    @DisplayName("PATCH (method không hỗ trợ) → 405, có header Allow")
    void unsupportedMethodReturns405Problem() throws Exception {
        mockMvc.perform(patch(PRODUCTS + "/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(header().exists("Allow"));
    }

    @Test
    @DisplayName("POST với Content-Type không phải JSON → 415")
    void unsupportedMediaTypeReturns415Problem() throws Exception {
        mockMvc.perform(post(PRODUCTS).contentType(MediaType.TEXT_PLAIN).content("hello"))
                .andExpect(status().isUnsupportedMediaType());
    }

    // ---------- Hàm hỗ trợ ----------

    private URI createProduct() throws Exception {
        return createProduct(randomSku());
    }

    private URI createProduct(String sku) throws Exception {
        String location = mockMvc.perform(
                        post(PRODUCTS).contentType(MediaType.APPLICATION_JSON).content(body(sku, 150000)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getHeader("Location");
        return URI.create(location);
    }

    private String body(String sku, long price) {
        return """
                {"sku":"%s","name":"Ao thun nam","description":"Cotton 100%%","price":%d,"categoryId":%d}
                """.formatted(sku, price, categoryId);
    }

    private static String randomSku() {
        return "TEST-" + randomSuffix();
    }

    private static String randomSuffix() {
        return UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }
}
