package io.github.tuantha8203.ecommerce.app.catalog;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.net.URI;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(ProductController.class)
@Import({ProductService.class, InMemoryProductRepository.class})
@DisplayName("ProductController")
class ProductControllerTest {

    private static final String PRODUCTS = "/api/v1/products";
    private static final String CREATE_BODY = """
            {"sku":"AO-THUN-001","name":"Ao thun nam","description":"Cotton 100%","price":150000}
            """;
    private static final String UPDATE_BODY = """
            {"sku":"AO-THUN-001","name":"Ao thun nam","description":"Cotton 100%","price":199000}
            """;
    private static final String INVALID_BODY = """
            {"sku":"ao thun","name":"","price":-5}
            """;

    @Autowired
    MockMvc mockMvc;

    // ---------- Luồng thành công (giữ nguyên từ P07) ----------

    @Test
    @DisplayName("POST tạo sản phẩm → 201, có Location và id")
    void createReturns201WithLocation() throws Exception {
        mockMvc.perform(post(PRODUCTS).contentType(MediaType.APPLICATION_JSON).content(CREATE_BODY)).andExpect(status().isCreated()).andExpect(header().string("Location", matchesPattern(".*/api/v1/products/\\d+"))).andExpect(jsonPath("$.id").isNumber()).andExpect(jsonPath("$.sku").value("AO-THUN-001"));
    }

    @Test
    @DisplayName("GET danh sách → 200, là một mảng")
    void listReturns200() throws Exception {
        createProduct();

        mockMvc.perform(get(PRODUCTS)).andExpect(status().isOk()).andExpect(jsonPath("$").isArray());
    }

    @Test
    @DisplayName("GET theo id tồn tại → 200")
    void getExistingReturns200() throws Exception {
        URI location = createProduct();

        mockMvc.perform(get(location)).andExpect(status().isOk()).andExpect(jsonPath("$.sku").value("AO-THUN-001"));
    }

    @Test
    @DisplayName("PUT sản phẩm tồn tại → 200 với dữ liệu mới")
    void updateExistingReturns200() throws Exception {
        URI location = createProduct();

        mockMvc.perform(put(location).contentType(MediaType.APPLICATION_JSON).content(UPDATE_BODY)).andExpect(status().isOk()).andExpect(jsonPath("$.price").value(199000));
    }

    @Test
    @DisplayName("DELETE sản phẩm tồn tại → 204, sau đó GET → 404")
    void deleteExistingReturns204() throws Exception {
        URI location = createProduct();

        mockMvc.perform(delete(location)).andExpect(status().isNoContent());
        mockMvc.perform(get(location)).andExpect(status().isNotFound());
    }

    // ---------- Lỗi: mọi trường hợp đều trả Problem Details ----------

    @Test
    @DisplayName("GET id không tồn tại → 404 Problem Details")
    void getMissingReturns404Problem() throws Exception {
        mockMvc.perform(get(PRODUCTS + "/999999")).andExpect(status().isNotFound()).andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON)).andExpect(jsonPath("$.status").value(404)).andExpect(jsonPath("$.title").value("Không tìm thấy")).andExpect(jsonPath("$.detail").value("Không tìm thấy sản phẩm có id = 999999")).andExpect(jsonPath("$.instance").value(PRODUCTS + "/999999"));
    }

    @Test
    @DisplayName("PUT id không tồn tại → 404, không tự tạo mới")
    void updateMissingReturns404() throws Exception {
        mockMvc.perform(put(PRODUCTS + "/999999").contentType(MediaType.APPLICATION_JSON).content(UPDATE_BODY)).andExpect(status().isNotFound()).andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    @DisplayName("DELETE id không tồn tại → 404")
    void deleteMissingReturns404() throws Exception {
        mockMvc.perform(delete(PRODUCTS + "/999999")).andExpect(status().isNotFound()).andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    @DisplayName("POST dữ liệu sai → 400, danh sách lỗi gọn và sắp theo tên trường")
    void createWithInvalidBodyReturns400Problem() throws Exception {
        mockMvc.perform(post(PRODUCTS).contentType(MediaType.APPLICATION_JSON).content(INVALID_BODY)).andExpect(status().isBadRequest()).andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON)).andExpect(header().doesNotExist("Location")).andExpect(jsonPath("$.title").value("Dữ liệu không hợp lệ")).andExpect(jsonPath("$.errors", hasSize(3))).andExpect(jsonPath("$.errors[*].field", containsInAnyOrder("name", "price", "sku"))).andExpect(jsonPath("$.errors[0].field").value("name")).andExpect(jsonPath("$.errors[0].message").value("không được để trống")).andExpect(jsonPath("$.errors[0].rejectedValue").doesNotExist());
    }

    @Test
    @DisplayName("PUT dữ liệu sai → 400, kể cả khi id không tồn tại (kiểm tra trước khi vào controller)")
    void updateWithInvalidBodyReturns400EvenIfMissing() throws Exception {
        mockMvc.perform(put(PRODUCTS + "/999999").contentType(MediaType.APPLICATION_JSON).content(INVALID_BODY)).andExpect(status().isBadRequest()).andExpect(jsonPath("$.title").value("Dữ liệu không hợp lệ"));
    }

    @Test
    @DisplayName("POST JSON hỏng → 400 Problem Details")
    void createWithMalformedJsonReturns400Problem() throws Exception {
        mockMvc.perform(post(PRODUCTS).contentType(MediaType.APPLICATION_JSON).content("{\"sku\":")).andExpect(status().isBadRequest()).andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON)).andExpect(jsonPath("$.title").value("Không đọc được request"));
    }

    @Test
    @DisplayName("PATCH (method không hỗ trợ) → 405 Problem Details, có header Allow")
    void unsupportedMethodReturns405Problem() throws Exception {
        mockMvc.perform(patch(PRODUCTS + "/1").contentType(MediaType.APPLICATION_JSON).content(UPDATE_BODY)).andExpect(status().isMethodNotAllowed()).andExpect(header().exists("Allow")).andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON)).andExpect(jsonPath("$.status").value(405));
    }

    @Test
    @DisplayName("POST với Content-Type không phải JSON → 415 Problem Details")
    void unsupportedMediaTypeReturns415Problem() throws Exception {
        mockMvc.perform(post(PRODUCTS).contentType(MediaType.TEXT_PLAIN).content("hello")).andExpect(status().isUnsupportedMediaType()).andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON)).andExpect(jsonPath("$.status").value(415));
    }

    /**
     * Tạo một sản phẩm và trả về URL của nó (lấy từ header Location).
     */
    private URI createProduct() throws Exception {
        String location = mockMvc.perform(post(PRODUCTS).contentType(MediaType.APPLICATION_JSON).content(CREATE_BODY)).andExpect(status().isCreated()).andReturn().getResponse().getHeader("Location");
        return URI.create(location);
    }
}