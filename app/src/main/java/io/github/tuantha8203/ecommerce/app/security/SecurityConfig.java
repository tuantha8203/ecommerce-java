package io.github.tuantha8203.ecommerce.app.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Authentication = "bạn là ai": access token JWT do Keycloak ký (P36) → thiếu/sai/hết hạn: 401.
 * Authorization  = "bạn được làm gì": luật theo URL + method, GIỮ NGUYÊN từ P35 → không đủ quyền: 403.
 * App không còn giữ mật khẩu nào: kiểm chữ ký bằng khoá công khai của Keycloak (JwtDecoder do Spring Boot tạo
 * từ spring.security.oauth2.resourceserver.jwt.*: chữ ký, iss, aud, exp/nbf).
 */
@Configuration(proxyBeanMethods = false)
@EnableMethodSecurity // P37: @PreAuthorize trên controller/service
class SecurityConfig {

    /**
     * Luật được duyệt TỪ TRÊN XUỐNG, luật khớp ĐẦU TIÊN quyết định: luật hẹp/nghiêm đặt trước, luật rộng đặt sau.
     */
    @Bean
    SecurityFilterChain apiSecurity(HttpSecurity http, ProblemResponses problems) throws Exception {
        http.authorizeHttpRequests(auth -> auth
                        // 1. Hạ tầng
                        .requestMatchers("/error").permitAll() // trang lỗi của Spring Boot: khoá lại thì lỗi 404/500 cũng thành 401
                        .requestMatchers("/actuator/health/**").permitAll().requestMatchers("/actuator/**").hasRole("ADMIN").requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        // 2. Quản trị
                        .requestMatchers("/api/v1/admin/**").hasRole("ADMIN").requestMatchers(HttpMethod.POST, "/api/v1/products/**").hasRole("ADMIN") // gồm cả ảnh (P34)
                        .requestMatchers(HttpMethod.PUT, "/api/v1/products/**").hasRole("ADMIN").requestMatchers(HttpMethod.DELETE, "/api/v1/products/**").hasRole("ADMIN").requestMatchers(HttpMethod.POST, "/api/v1/orders/*/pay", "/api/v1/orders/*/ship", "/api/v1/orders/*/deliver").hasRole("ADMIN")
                        // 3. Cần đăng nhập (P37: chỉ đơn của chính mình)
                        .requestMatchers("/api/v1/orders/**").authenticated()
                        // 4. Công khai
                        .requestMatchers(HttpMethod.GET, "/api/v1/products/**", "/api/v1/payment-methods", "/api/v1/shipping/quotes").permitAll().requestMatchers("/api/v1/cart/**").permitAll() // giỏ hàng dùng được cả khi chưa đăng nhập (spec)
                        // 5. Mặc định: endpoint mới quên khai báo → chỉ ADMIN, không vô tình mở cho cả thế giới
                        .anyRequest().hasRole("ADMIN")).oauth2ResourceServer(oauth2 -> oauth2.jwt(jwt -> jwt.jwtAuthenticationConverter(keycloakJwtConverter())).authenticationEntryPoint(problems::unauthorized)).exceptionHandling(errors -> errors.authenticationEntryPoint(problems::unauthorized).accessDeniedHandler(problems::forbidden))
                // Không session: mỗi request mang token của nó
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // CSRF lợi dụng việc trình duyệt TỰ gửi cookie/Basic. Bearer token không bao giờ được gửi tự động → tắt an toàn
                .csrf(AbstractHttpConfigurer::disable);
        return http.build();
    }

    /**
     * Role lấy từ realm_access.roles (Keycloak), không từ "scope". Tên người dùng lấy từ preferred_username
     * (mặc định là "sub", một UUID khó đọc trong log).
     */
    static JwtAuthenticationConverter keycloakJwtConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(KeycloakRealmRoles::fromJwt);
        converter.setPrincipalClaimName("preferred_username");
        return converter;
    }
}