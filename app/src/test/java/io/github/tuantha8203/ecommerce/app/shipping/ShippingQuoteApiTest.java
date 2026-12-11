package io.github.tuantha8203.ecommerce.app.shipping;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.lessThan;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.tuantha8203.ecommerce.app.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

@IntegrationTest
@DisplayName("API báo giá vận chuyển")
class ShippingQuoteApiTest {

    @Autowired
    MockMvc mockMvc;

    @Test
    @DisplayName("song song: đủ 3 hãng, SLOW_POST bị TIMEOUT, cả request dưới 1 giây")
    void parallelQuotesAllCarriers() throws Exception {
        mockMvc.perform(get("/api/v1/shipping/quotes").param("weightGrams", "1200"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mode").value("PARALLEL"))
                .andExpect(jsonPath("$.quotes.length()").value(3))
                .andExpect(
                        jsonPath("$.quotes[?(@.carrier == 'SLOW_POST')].status").value(hasItem("TIMEOUT")))
                .andExpect(jsonPath("$.cheapest.carrier").value("ECO_SHIP"))
                .andExpect(jsonPath("$.elapsedMs").value(lessThan(1_000)));
    }

    @Test
    @DisplayName("khối lượng không hợp lệ: 400")
    void invalidWeightIsRejected() throws Exception {
        mockMvc.perform(get("/api/v1/shipping/quotes").param("weightGrams", "0"))
                .andExpect(status().isBadRequest());
    }
}
