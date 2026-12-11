package io.github.tuantha8203.ecommerce.app.catalog.internal;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.tuantha8203.ecommerce.app.catalog.CatalogUnavailableException;
import io.github.tuantha8203.ecommerce.app.catalog.CatalogUnavailableException.Reason;
import io.github.tuantha8203.ecommerce.common.web.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.ResourceAccessException;

/**
 * P41: CatalogUnavailableException thành 503 Problem Details, KHÔNG rơi vào handler Exception.class (500)
 * của GlobalExceptionHandler. GlobalExceptionHandler được đăng ký TRƯỚC: thắng phải nhờ @Order.
 */
class CatalogExceptionHandlerTest {

    /**
     * Cần @RestController: thiếu nó thì MockMvc không coi đây là controller, URL không tồn tại (404).
     * Không lo bị @SpringBootTest khác quét trúng: Spring Boot bỏ qua class lồng trong class test (TestTypeExcludeFilter).
     */
    @RestController
    static class FailingController {

        @GetMapping("/test/catalog-timeout")
        void fail() {
            throw new CatalogUnavailableException(Reason.TIMEOUT, new ResourceAccessException("I/O error"));
        }
    }

    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new FailingController())
            .setControllerAdvice(new GlobalExceptionHandler(), new CatalogExceptionHandler())
            .build();

    @Test
    void catalogUnavailableBecomes503ProblemInsteadOf500() throws Exception {
        mvc.perform(get("/test/catalog-timeout"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(header().string(HttpHeaders.RETRY_AFTER, CatalogExceptionHandler.RETRY_AFTER_SECONDS))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(503))
                .andExpect(jsonPath("$.reason").value("TIMEOUT"))
                .andExpect(jsonPath("$.instance").value("/test/catalog-timeout"));
    }
}
