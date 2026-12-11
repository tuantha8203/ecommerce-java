package io.github.tuantha8203.ecommerce.app.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.tuantha8203.ecommerce.app.IntegrationTest;
import jakarta.servlet.Filter;

import java.util.List;
import java.util.stream.Stream;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/**
 * Bảng phân quyền, kiểm bằng ĐĂNG NHẬP THẬT (HTTP Basic → BCrypt), trên MockMvc KHÔNG có user mặc định.
 * "Được phép" = không phải 401/403 (có thể là 200, 400 vì body rỗng, 404 vì id không có): ta chỉ kiểm cánh cửa, không kiểm nghiệp vụ.
 */
@IntegrationTest
@DisplayName("Phân quyền API")
class SecurityRulesTest {

    record Endpoint(String method, String path) {
        @Override
        public String toString() {
            return method + " " + path;
        }
    }

    static Stream<Endpoint> adminEndpoints() {
        return Stream.of(new Endpoint("GET", "/api/v1/admin/inventory/999999"), new Endpoint("POST", "/api/v1/admin/catalog/search-fields/rebuild"), new Endpoint("POST", "/api/v1/products"), new Endpoint("PUT", "/api/v1/products/999999"), new Endpoint("DELETE", "/api/v1/products/999999"), new Endpoint("POST", "/api/v1/products/999999/images/upload-url"), new Endpoint("POST", "/api/v1/orders/999999/pay"), new Endpoint("POST", "/api/v1/orders/999999/ship"), new Endpoint("POST", "/api/v1/orders/999999/deliver"), new Endpoint("GET", "/actuator/metrics"));
    }

    static Stream<Endpoint> customerEndpoints() {
        return Stream.of(new Endpoint("GET", "/api/v1/orders"), new Endpoint("GET", "/api/v1/orders/999999"), new Endpoint("POST", "/api/v1/orders"), new Endpoint("POST", "/api/v1/orders/999999/cancel"), new Endpoint("POST", "/api/v1/orders/999999/payments"));
    }

    static Stream<Endpoint> publicEndpoints() {
        return Stream.of(new Endpoint("GET", "/api/v1/products"), new Endpoint("GET", "/api/v1/products/999999"), new Endpoint("GET", "/api/v1/products/search?q=ao"), new Endpoint("GET", "/api/v1/payment-methods"), new Endpoint("GET", "/api/v1/shipping/quotes?weightGrams=1000"), new Endpoint("GET", "/api/v1/cart"), new Endpoint("GET", "/actuator/health"), new Endpoint("GET", "/v3/api-docs"), new Endpoint("GET", "/swagger-ui/index.html"));
    }

    @Autowired
    WebApplicationContext context;

    @Autowired
    FilterChainProxy filterChainProxy;

    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build(); // KHÔNG có user mặc định
    }

    @ParameterizedTest(name = "ẩn danh → 401: {0}")
    @MethodSource("adminEndpoints")
    void anonymousCannotUseAdminApi(Endpoint endpoint) throws Exception {
        call(endpoint, null).andExpect(status().isUnauthorized()).andExpect(header().string("WWW-Authenticate", Matchers.startsWith("Basic"))).andExpect(content().contentType("application/problem+json")).andExpect(jsonPath("$.status").value(401));
    }

    @ParameterizedTest(name = "customer → 403: {0}")
    @MethodSource("adminEndpoints")
    void customerCannotUseAdminApi(Endpoint endpoint) throws Exception {
        call(endpoint, asCustomer()).andExpect(status().isForbidden()).andExpect(jsonPath("$.title").value("Không có quyền"));
    }

    @ParameterizedTest(name = "admin → qua cửa: {0}")
    @MethodSource("adminEndpoints")
    void adminCanUseAdminApi(Endpoint endpoint) throws Exception {
        call(endpoint, asAdmin()).andExpect(notBlocked());
    }

    @ParameterizedTest(name = "ẩn danh → 401: {0}")
    @MethodSource("customerEndpoints")
    void anonymousCannotUseOrders(Endpoint endpoint) throws Exception {
        call(endpoint, null).andExpect(status().isUnauthorized());
    }

    @ParameterizedTest(name = "customer → qua cửa: {0}")
    @MethodSource("customerEndpoints")
    void customerCanUseOrders(Endpoint endpoint) throws Exception {
        call(endpoint, asCustomer()).andExpect(notBlocked());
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
        call(unknown, asCustomer()).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("sai mật khẩu: 401, giống hệt user không tồn tại (không lộ user nào có thật)")
    void wrongPasswordIsUnauthorized() throws Exception {
        Endpoint admin = new Endpoint("GET", "/api/v1/admin/inventory/999999");
        String wrongPassword = call(admin, httpBasic("admin", "sai-mat-khau")).andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString();
        String unknownUser = call(admin, httpBasic("khong-co-ai", "sai-mat-khau")).andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString();
        assertThat(wrongPassword).isEqualTo(unknownUser);
    }

    @Test
    @DisplayName("filter chain: nạp context → xác thực Basic → dịch lỗi → phân quyền, đúng thứ tự")
    void filterChainOrder() {
        List<String> filters = filterChainProxy.getFilterChains().getFirst().getFilters().stream().map(Filter::getClass).map(Class::getSimpleName).toList();

        assertThat(filters).containsSubsequence("SecurityContextHolderFilter", "BasicAuthenticationFilter", "AnonymousAuthenticationFilter", "ExceptionTranslationFilter", "AuthorizationFilter");
        assertThat(filters.getLast()).isEqualTo("AuthorizationFilter"); // cửa cuối cùng trước controller
    }

    // ---------------------------------------------------------------- tiện ích

    private static RequestPostProcessor asAdmin() {
        return httpBasic("admin", IntegrationTest.ADMIN_PASSWORD);
    }

    private static RequestPostProcessor asCustomer() {
        return httpBasic("customer", IntegrationTest.CUSTOMER_PASSWORD);
    }

    private static ResultMatcher notBlocked() {
        return result -> assertThat(result.getResponse().getStatus()).as("không được là 401/403").isNotIn(401, 403);
    }

    private ResultActions call(Endpoint endpoint, RequestPostProcessor credentials) throws Exception {
        MockHttpServletRequestBuilder request = MockMvcRequestBuilders.request(HttpMethod.valueOf(endpoint.method()), endpoint.path());
        if (endpoint.method().equals("POST") || endpoint.method().equals("PUT")) {
            request.contentType(MediaType.APPLICATION_JSON).content("{}"); // body rỗng: qua cửa rồi thì 400, không đụng dữ liệu
        }
        if (credentials != null) {
            request.with(credentials);
        }
        return mvc.perform(request);
    }
}