package io.github.tuantha8203.ecommerce.app.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.util.Assert;

/**
 * Authentication = "bạn là ai" (HTTP Basic + BCrypt) → sai/thiếu: 401.
 * Authorization  = "bạn được làm gì" (luật theo URL + method) → không đủ quyền: 403.
 */
@Configuration(proxyBeanMethods = false)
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
                        .anyRequest().hasRole("ADMIN")).httpBasic(basic -> basic.authenticationEntryPoint(problems::unauthorized)).exceptionHandling(errors -> errors.authenticationEntryPoint(problems::unauthorized).accessDeniedHandler(problems::forbidden))
                // Không session: mỗi request tự chứng minh danh tính (Basic bây giờ, JWT ở P36)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // CSRF lợi dụng việc trình duyệt TỰ gửi cookie. API stateless không dùng cookie đăng nhập → tắt (xem learn note về Basic)
                .csrf(AbstractHttpConfigurer::disable);
        return http.build();
    }

    /**
     * "{bcrypt}$2a$10$…": DelegatingPasswordEncoder ghi kèm thuật toán → sau này đổi thuật toán mà hash cũ vẫn kiểm được.
     */
    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    /**
     * P35 tạm thời. Có bean này thì Spring Boot không tự tạo user "user" với mật khẩu in ra log nữa.
     * Mật khẩu chỉ nằm trong bộ nhớ dưới dạng hash; bản rõ đến từ .env.
     */
    @Bean
    UserDetailsService users(PasswordEncoder encoder, @Value("${app.security.admin-password}") String adminPassword, @Value("${app.security.customer-password}") String customerPassword) {
        Assert.hasText(adminPassword, "APP_ADMIN_PASSWORD đang rỗng: điền vào .env");
        Assert.hasText(customerPassword, "APP_CUSTOMER_PASSWORD đang rỗng: điền vào .env");
        return new InMemoryUserDetailsManager(User.withUsername("admin").password(encoder.encode(adminPassword)).roles("ADMIN").build(), User.withUsername("customer").password(encoder.encode(customerPassword)).roles("CUSTOMER").build());
    }
}