package io.github.tuantha8203.ecommerce.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.Filter;
import java.time.Instant;
import java.util.List;
import java.util.stream.Stream;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/**
 * Bảng phân quyền của catalog-service (P40, cùng mô hình với monolith P35–P37), kiểm bằng TOKEN THẬT
 * (JWT RS256, cùng cấu trúc Keycloak) trên MockMvc KHÔNG có user mặc định.
 * "Được phép" = không phải 401/403 (có thể là 200, 400 vì body rỗng, 404 vì id không có): ta chỉ kiểm cánh cửa.
 */
@IntegrationTest
@DisplayName("Phân quyền API của catalog-service")
class SecurityRulesTest {

    record Endpoint(String method, String path) {
        @Override
        public String toString() {
            return method + " " + path;
        }
    }

    static Stream<Endpoint> adminEndpoints() {
        return Stream.of(
                new Endpoint("POST", "/api/v1/admin/catalog/search-fields/rebuild"),
                new Endpoint("POST", "/api/v1/products"),
                new Endpoint("PUT", "/api/v1/products/999999"),
                new Endpoint("DELETE", "/api/v1/products/999999"),
                new Endpoint("POST", "/api/v1/products/999999/images/upload-url"),
                new Endpoint("GET", "/actuator/metrics"));
    }

    static Stream<Endpoint> publicEndpoints() {
        return Stream.of(
                new Endpoint("GET", "/api/v1/products"),
                new Endpoint("GET", "/api/v1/products/999999"),
                new Endpoint("GET", "/api/v1/products/search?q=ao"),
                new Endpoint("GET", "/api/v1/products/summaries?ids=1,2"),
                new Endpoint("GET", "/actuator/health"),
                new Endpoint("GET", "/v3/api-docs"),
                new Endpoint("GET", "/swagger-ui/index.html"));
    }

    static final Endpoint ADMIN_ENDPOINT = new Endpoint("GET", "/actuator/metrics");

    @Autowired
    WebApplicationContext context;

    @Autowired
    FilterChainProxy filterChainProxy;

    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build(); // KHÔNG có user mặc định
    }

    @ParameterizedTest(name = "ẩn danh → 401: {0}")
    @MethodSource("adminEndpoints")
    void anonymousCannotUseAdminApi(Endpoint endpoint) throws Exception {
        call(endpoint, null)
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, Matchers.startsWith("Bearer")))
                .andExpect(content().contentType("application/problem+json"))
                .andExpect(jsonPath("$.status").value(401));
    }

    @ParameterizedTest(name = "customer → 403: {0}")
    @MethodSource("adminEndpoints")
    void customerCannotUseAdminApi(Endpoint endpoint) throws Exception {
        call(endpoint, TestJwts.customer())
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.title").value("Không có quyền"));
    }

    @ParameterizedTest(name = "admin → qua cửa: {0}")
    @MethodSource("adminEndpoints")
    void adminCanUseAdminApi(Endpoint endpoint) throws Exception {
        call(endpoint, TestJwts.admin()).andExpect(notBlocked());
    }

    @ParameterizedTest(name = "ẩn danh → qua cửa: {0}")
    @MethodSource("publicEndpoints")
    void anyoneCanUsePublicApi(Endpoint endpoint) throws Exception {
        call(endpoint, null).andExpect(notBlocked());
    }

    @Test
    @DisplayName("URL chưa có luật nào: mặc định chỉ ADMIN (ẩn danh 401, customer 403)")
    void unknownEndpointsAreLockedByDefault() throws Exception {
        Endpoint unknown = new Endpoint("GET", "/api/v1/endpoint-moi-quen-khai-bao");
        call(unknown, null).andExpect(status().isUnauthorized());
        call(unknown, TestJwts.customer()).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("token hết hạn 2 phút: 401 invalid_token")
    void expiredTokenIsRejected() throws Exception {
        String expired = TestJwts.token("admin", "ADMIN")
                .expiresAt(Instant.now().minusSeconds(120))
                .build();

        call(ADMIN_ENDPOINT, expired)
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, Matchers.containsString("invalid_token")))
                .andExpect(jsonPath("$.title").value("Token không hợp lệ"));
    }

    @Test
    @DisplayName("token ký bằng khoá lạ (giả mạo): 401")
    void tokenSignedByUnknownKeyIsRejected() throws Exception {
        call(
                        ADMIN_ENDPOINT,
                        TestJwts.token("admin", "ADMIN").signedWithForeignKey().build())
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("token cấp cho API khác (aud sai): 401")
    void tokenForAnotherAudienceIsRejected() throws Exception {
        call(
                        ADMIN_ENDPOINT,
                        TestJwts.token("admin", "ADMIN").audience("another-api").build())
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("filter chain: nạp context → xác thực Bearer → dịch lỗi → phân quyền, đúng thứ tự")
    void filterChainOrder() {
        List<String> filters = filterChainProxy.getFilterChains().getLast().getFilters().stream()
                .map(Filter::getClass)
                .map(Class::getSimpleName)
                .toList();

        assertThat(filters)
                .containsSubsequence(
                        "SecurityContextHolderFilter",
                        "BearerTokenAuthenticationFilter",
                        "AnonymousAuthenticationFilter",
                        "ExceptionTranslationFilter",
                        "AuthorizationFilter");
        assertThat(filters.getLast()).isEqualTo("AuthorizationFilter");
    }

    private static ResultMatcher notBlocked() {
        return result -> assertThat(result.getResponse().getStatus())
                .as("không được là 401/403")
                .isNotIn(401, 403);
    }

    private ResultActions call(Endpoint endpoint, String bearerToken) throws Exception {
        MockHttpServletRequestBuilder request =
                MockMvcRequestBuilders.request(HttpMethod.valueOf(endpoint.method()), endpoint.path());
        if (endpoint.method().equals("POST") || endpoint.method().equals("PUT")) {
            request.contentType(MediaType.APPLICATION_JSON).content("{}");
        }
        if (bearerToken != null) {
            request.header(HttpHeaders.AUTHORIZATION, "Bearer " + bearerToken);
        }
        return mvc.perform(request);
    }
}
