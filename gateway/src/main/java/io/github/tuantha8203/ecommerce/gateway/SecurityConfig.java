package io.github.tuantha8203.ecommerce.gateway;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;

/**
 * P42: kiểm JWT tại cổng (authentication). Token giả, hết hạn, sai issuer/audience bị chặn ngay ở đây,
 * không tốn tài nguyên của service phía sau.
 * Phân quyền theo role (ADMIN, CUSTOMER, chủ đơn hàng) VẪN do từng service làm: gateway không biết nghiệp vụ,
 * và service vẫn tự kiểm JWT lần nữa (defense in depth) phòng khi có ai gọi thẳng vào :8080/:8081.
 * Danh sách công khai phải KHỚP với SecurityConfig của service: gateway chặt hơn thì phá API công khai.
 * Đây là WebFlux nên dùng ServerHttpSecurity / SecurityWebFilterChain, không phải HttpSecurity như ở monolith.
 */
@Configuration(proxyBeanMethods = false)
@EnableWebFluxSecurity
class SecurityConfig {

    @Bean
    SecurityWebFilterChain gatewaySecurity(ServerHttpSecurity http) {
        return http
                // API không dùng cookie/session: CSRF không áp dụng. Để mặc định thì mọi POST/PUT/DELETE bị 403
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
                .formLogin(ServerHttpSecurity.FormLoginSpec::disable)
                .authorizeExchange(exchange -> exchange
                        // Health của chính gateway
                        .pathMatchers("/actuator/health/**")
                        .permitAll()
                        // catalog-service: xem, tìm, facet sản phẩm
                        .pathMatchers(HttpMethod.GET, "/api/v1/products/**")
                        .permitAll()
                        // monolith: danh sách phương thức thanh toán, báo giá vận chuyển
                        .pathMatchers(HttpMethod.GET, "/api/v1/payment-methods", "/api/v1/shipping/quotes")
                        .permitAll()
                        // monolith: giỏ dùng được khi chưa đăng nhập (CartController quyết định chủ giỏ)
                        .pathMatchers("/api/v1/cart/**")
                        .permitAll()
                        // Còn lại: phải có JWT hợp lệ. Role do service kiểm
                        .anyExchange()
                        .authenticated())
                .oauth2ResourceServer(oauth2 -> oauth2.jwt(Customizer.withDefaults()))
                .build();
    }
}
