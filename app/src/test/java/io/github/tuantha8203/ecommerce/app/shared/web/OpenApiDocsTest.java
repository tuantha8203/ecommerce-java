package io.github.tuantha8203.ecommerce.app.shared.web;

import static org.hamcrest.Matchers.hasItems;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.tuantha8203.ecommerce.app.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

@IntegrationTest
@DisplayName("OpenAPI docs")
class OpenApiDocsTest {

    @Autowired
    MockMvc mockMvc;

    @Test
    @DisplayName("/v3/api-docs mô tả đủ endpoint, status code và ràng buộc")
    void apiDocsDescribeProductEndpoints() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("Ecommerce Java API"))
                .andExpect(jsonPath("$.paths['/api/v1/products'].post.responses['201']")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/v1/products'].post.responses['400']")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/v1/products/{id}'].get.responses['404']")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/v1/products/{id}'].delete.responses['204']")
                        .exists())
                .andExpect(jsonPath("$.components.schemas.ProductRequest.required", hasItems("sku", "name", "price")));
    }

    @Test
    @DisplayName("Swagger UI được phục vụ")
    void swaggerUiIsServed() throws Exception {
        mockMvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
    }
}
