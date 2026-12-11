package io.github.tuantha8203.ecommerce.app.security;

import io.github.tuantha8203.ecommerce.common.security.KeycloakRealmRoles;
import io.github.tuantha8203.ecommerce.common.security.ProblemResponses;
import java.time.Duration;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.header.writers.CrossOriginResourcePolicyHeaderWriter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * Authentication = "bạn là ai": access token JWT do Keycloak ký (P36) → thiếu/sai/hết hạn: 401.
 * Authorization  = "bạn được làm gì": luật URL (P35) + @PreAuthorize (P37) → không đủ quyền: 403.
 * P38: CORS theo danh sách origin, CSP/Referrer-Policy/Permissions-Policy, và chuỗi filter RIÊNG cho Swagger UI.
 */
@Configuration(proxyBeanMethods = false)
@EnableMethodSecurity // P37: @PreAuthorize trên controller/service
class SecurityConfig {

    /**
     * API chỉ trả JSON: không tải gì, không được nhúng vào trang nào.
     */
    static final String API_CSP = "default-src 'none'; frame-ancestors 'none'";

    /**
     * Swagger UI là trang HTML có script/style của chính nó: chỉ cho phép tải từ cùng origin.
     */
    static final String SWAGGER_CSP =
            "default-src 'self'; img-src 'self' data:; style-src 'self' 'unsafe-inline'; script-src 'self';"
                    + " frame-ancestors 'none'";

    /**
     * Chuỗi cho Swagger UI và OpenAPI: công khai, CSP nới hơn API. @Order(1): xét TRƯỚC chuỗi API;
     * request nào khớp securityMatcher thì chỉ đi qua chuỗi này.
     */
    @Bean
    @Order(1)
    SecurityFilterChain swaggerSecurity(HttpSecurity http) throws Exception {
        http.securityMatcher("/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**")
                .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
                .headers(headers -> headers.contentSecurityPolicy(csp -> csp.policyDirectives(SWAGGER_CSP))
                        .referrerPolicy(referrer -> referrer.policy(ReferrerPolicy.NO_REFERRER)))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .csrf(AbstractHttpConfigurer::disable);
        return http.build();
    }

    /**
     * Luật được duyệt TỪ TRÊN XUỐNG, luật khớp ĐẦU TIÊN quyết định: luật hẹp/nghiêm đặt trước, luật rộng đặt sau.
     */
    @Bean
    @Order(2)
    SecurityFilterChain apiSecurity(HttpSecurity http, ProblemResponses problems) throws Exception {
        http.authorizeHttpRequests(auth -> auth
                        // 1. Hạ tầng
                        .requestMatchers("/error")
                        .permitAll() // trang lỗi của Spring Boot: khoá lại thì lỗi 404/500 cũng thành 401
                        .requestMatchers("/actuator/health/**")
                        .permitAll()
                        .requestMatchers("/actuator/**")
                        .hasRole("ADMIN")
                        // 2. Quản trị
                        .requestMatchers("/api/v1/admin/**")
                        .hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/v1/products/**")
                        .hasRole("ADMIN") // gồm cả ảnh (P34)
                        .requestMatchers(HttpMethod.PUT, "/api/v1/products/**")
                        .hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/products/**")
                        .hasRole("ADMIN")
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/v1/orders/*/pay",
                                "/api/v1/orders/*/ship",
                                "/api/v1/orders/*/deliver")
                        .hasRole("ADMIN")
                        // 3. Cần đăng nhập (P37: chỉ đơn của chính mình)
                        .requestMatchers("/api/v1/orders/**")
                        .authenticated()
                        // 4. Công khai
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/v1/products/**",
                                "/api/v1/payment-methods",
                                "/api/v1/shipping/quotes")
                        .permitAll()
                        .requestMatchers("/api/v1/cart/**")
                        .permitAll() // giỏ dùng được cả khi chưa đăng nhập; chủ giỏ do CartController quyết định
                        // 5. Mặc định: endpoint mới quên khai báo → chỉ ADMIN, không vô tình mở cho cả thế giới
                        .anyRequest()
                        .hasRole("ADMIN"))
                .oauth2ResourceServer(
                        oauth2 -> oauth2.jwt(jwt -> jwt.jwtAuthenticationConverter(keycloakJwtConverter()))
                                .authenticationEntryPoint(problems::unauthorized))
                .exceptionHandling(errors -> errors.authenticationEntryPoint(problems::unauthorized)
                        .accessDeniedHandler(problems::forbidden))
                // CorsFilter đứng TRƯỚC xác thực: preflight (OPTIONS, không có token) được trả lời ngay, origin lạ bị
                // từ chối 403
                .cors(Customizer.withDefaults())
                .headers(headers -> headers.contentSecurityPolicy(csp -> csp.policyDirectives(API_CSP))
                        .referrerPolicy(referrer -> referrer.policy(ReferrerPolicy.NO_REFERRER))
                        .permissionsPolicyHeader(permissions ->
                                permissions.policy("camera=(), microphone=(), geolocation=(), payment=()"))
                        .crossOriginResourcePolicy(corp -> corp.policy(
                                CrossOriginResourcePolicyHeaderWriter.CrossOriginResourcePolicy.SAME_ORIGIN)))
                // Không session: mỗi request mang token của nó
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // CSRF lợi dụng việc trình duyệt TỰ gửi cookie/Basic. Bearer token không bao giờ được gửi tự động → tắt
                // an toàn
                .csrf(AbstractHttpConfigurer::disable);
        return http.build();
    }

    /**
     * CORS KHÔNG phải cơ chế bảo vệ server: nó là luật trình duyệt áp lên JavaScript của TRANG KHÁC.
     * curl hay Postman không gửi Origin nên không bị ảnh hưởng. Đăng nhập dùng Bearer (không cookie) → allowCredentials = false.
     */
    @Bean
    CorsConfigurationSource corsConfigurationSource(@Value("${app.cors.allowed-origins}") List<String> allowedOrigins) {
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOrigins(allowedOrigins);
        cors.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        cors.setAllowedHeaders(List.of("Authorization", "Content-Type", "Idempotency-Key", "X-Cart-Id"));
        cors.setExposedHeaders(List.of("Location", "Idempotent-Replayed", "WWW-Authenticate"));
        cors.setAllowCredentials(false);
        cors.setMaxAge(Duration.ofHours(1)); // trình duyệt nhớ kết quả preflight 1 giờ
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", cors);
        return source;
    }

    /**
     * Role lấy từ realm_access.roles (Keycloak), không từ "scope". Tên người dùng lấy từ preferred_username
     * (mặc định là "sub", một UUID khó đọc trong log).
     */
    static JwtAuthenticationConverter keycloakJwtConverter() {
        return KeycloakRealmRoles.jwtAuthenticationConverter(); // P40: logic ở common, dùng chung với catalog-service
    }
}
