package io.github.tuantha8203.ecommerce.app.security;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.tuantha8203.ecommerce.app.IntegrationTest;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

@IntegrationTest
@DisplayName("Security headers và CORS")
class SecurityHeadersTest {

    static final String FRONTEND = "http://localhost:3000";
    static final String EVIL = "https://evil.example";

    @Autowired
    WebApplicationContext context;

    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    @DisplayName("response của API có đủ header bảo mật, CSP chặt nhất")
    void apiResponsesCarryStrictHeaders() throws Exception {
        mvc.perform(get("/api/v1/payment-methods"))
                .andExpect(header().string("Content-Security-Policy", SecurityConfig.API_CSP))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("Referrer-Policy", "no-referrer"))
                .andExpect(header().string("Permissions-Policy", Matchers.containsString("camera=()")))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, Matchers.containsString("no-store")))
                .andExpect(header().string("Cross-Origin-Resource-Policy", "same-origin"));
    }

    @Test
    @DisplayName("Swagger UI đi chuỗi filter riêng, CSP cho phép script/style của chính nó")
    void swaggerUiGetsItsOwnCsp() throws Exception {
        mvc.perform(get("/swagger-ui/index.html"))
                .andExpect(header().string("Content-Security-Policy", SecurityConfig.SWAGGER_CSP));
    }

    @Test
    @DisplayName("preflight từ frontend được phép: 200 + Access-Control-Allow-Origin, KHÔNG cần token")
    void preflightFromAllowedOriginSucceeds() throws Exception {
        mvc.perform(options("/api/v1/orders")
                        .header(HttpHeaders.ORIGIN, FRONTEND)
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "authorization,content-type"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, FRONTEND))
                .andExpect(header().exists(HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS));
    }

    @Test
    @DisplayName("preflight từ origin lạ: 403, không có Access-Control-Allow-Origin")
    void preflightFromUnknownOriginIsRejected() throws Exception {
        mvc.perform(options("/api/v1/payment-methods")
                        .header(HttpHeaders.ORIGIN, EVIL)
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
    }

    @Test
    @DisplayName("request thật mang Origin lạ: 403 (trình duyệt sẽ không cho JavaScript của trang đó đọc kết quả)")
    void crossOriginRequestFromUnknownOriginIsRejected() throws Exception {
        mvc.perform(get("/api/v1/payment-methods").header(HttpHeaders.ORIGIN, EVIL))
                .andExpect(status().isForbidden());
    }
}
