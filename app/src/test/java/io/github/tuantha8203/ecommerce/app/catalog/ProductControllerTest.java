package io.github.tuantha8203.ecommerce.app.catalog;

import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
    @DisplayName("GET theo id không tồn tại → 404")
    void getMissingReturns404() throws Exception {
        mockMvc.perform(get(PRODUCTS + "/999999")).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("PUT sản phẩm tồn tại → 200 với dữ liệu mới")
    void updateExistingReturns200() throws Exception {
        URI location = createProduct();

        mockMvc.perform(put(location).contentType(MediaType.APPLICATION_JSON).content(UPDATE_BODY)).andExpect(status().isOk()).andExpect(jsonPath("$.price").value(199000));
    }

    @Test
    @DisplayName("PUT sản phẩm không tồn tại → 404, không tự tạo mới")
    void updateMissingReturns404() throws Exception {
        mockMvc.perform(put(PRODUCTS + "/999999").contentType(MediaType.APPLICATION_JSON).content(UPDATE_BODY)).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("DELETE sản phẩm tồn tại → 204, sau đó GET → 404")
    void deleteExistingReturns204() throws Exception {
        URI location = createProduct();

        mockMvc.perform(delete(location)).andExpect(status().isNoContent());
        mockMvc.perform(get(location)).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("DELETE sản phẩm không tồn tại → 404")
    void deleteMissingReturns404() throws Exception {
        mockMvc.perform(delete(PRODUCTS + "/999999")).andExpect(status().isNotFound());
    }

    /**
     * Tạo một sản phẩm và trả về URL của nó (lấy từ header Location).
     */
    private URI createProduct() throws Exception {
        String location = mockMvc.perform(post(PRODUCTS).contentType(MediaType.APPLICATION_JSON).content(CREATE_BODY)).andExpect(status().isCreated()).andReturn().getResponse().getHeader("Location");
        return URI.create(location);
    }

    @Test
    @DisplayName("POST dữ liệu sai → 400, không tạo sản phẩm")
    void createWithInvalidBodyReturns400() throws Exception {
        mockMvc.perform(post(PRODUCTS).contentType(MediaType.APPLICATION_JSON).content(INVALID_BODY)).andExpect(status().isBadRequest()).andExpect(header().doesNotExist("Location"));
    }

    @Test
    @DisplayName("PUT dữ liệu sai → 400, kể cả khi id không tồn tại (kiểm tra trước khi vào controller)")
    void updateWithInvalidBodyReturns400EvenIfMissing() throws Exception {
        mockMvc.perform(put(PRODUCTS + "/999999").contentType(MediaType.APPLICATION_JSON).content(INVALID_BODY)).andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST JSON hỏng → 400")
    void createWithMalformedJsonReturns400() throws Exception {
        mockMvc.perform(post(PRODUCTS).contentType(MediaType.APPLICATION_JSON).content("{\"sku\":")).andExpect(status().isBadRequest());
    }
}