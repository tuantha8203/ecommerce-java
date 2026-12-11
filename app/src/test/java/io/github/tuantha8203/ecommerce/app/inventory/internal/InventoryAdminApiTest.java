package io.github.tuantha8203.ecommerce.app.inventory;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.tuantha8203.ecommerce.app.InMemoryProductLookup;
import io.github.tuantha8203.ecommerce.app.IntegrationTest;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@IntegrationTest
@DisplayName("API admin tồn kho")
class InventoryAdminApiTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    InMemoryProductLookup catalog;

    @Autowired
    JdbcClient jdbc;

    Long productId;

    @BeforeEach
    void createProduct() {
        String suffix = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        productId = catalog.add("INV-" + suffix, "Hang kho", new BigDecimal("100000"));
    }

    @AfterEach
    void cleanUp() {
        jdbc.sql("delete from stock_items where product_id = :id")
                .param("id", productId)
                .update();
        catalog.remove(productId);
    }

    @Test
    @DisplayName("PUT tạo rồi cập nhật tồn kho; version tăng sau mỗi lần ghi")
    void putCreatesThenUpdates() throws Exception {
        putStock(productId, 5)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(5))
                .andExpect(jsonPath("$.reserved").value(0))
                .andExpect(jsonPath("$.version").value(0));

        putStock(productId, 8).andExpect(jsonPath("$.version").value(1));

        mockMvc.perform(get("/api/v1/admin/inventory/{id}", productId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(8));
    }

    @Test
    @DisplayName("sản phẩm không tồn tại: 404")
    void unknownProductIsRejected() throws Exception {
        putStock(999_999L, 5).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("tồn kho âm: 400")
    void negativeStockIsRejected() throws Exception {
        putStock(productId, -1).andExpect(status().isBadRequest());
    }

    private ResultActions putStock(Long id, int available) throws Exception {
        return mockMvc.perform(put("/api/v1/admin/inventory/{id}", id)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"available\":%d}".formatted(available)));
    }
}
