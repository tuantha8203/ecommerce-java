package io.github.tuantha8203.ecommerce.app;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;

/**
 * Integration test: dựng cả app trên PostgreSQL trong container.
 * Mọi test class dùng CÙNG một cấu hình → Spring tái sử dụng một context (context caching)
 * → cả lần chạy chỉ khởi động MỘT container.
 * orders.expiry.cron=-: tắt lịch chạy ngầm của job nhả hàng (P33); test tự gọi job khi cần.
 * TestJwtConfiguration: kiểm token do TestJwts ký thay cho Keycloak thật (P36).
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@SpringBootTest(
        properties = {
            "spring.jpa.properties.hibernate.generate_statistics=true",
            "orders.expiry.cron=-",
            // P39: application.yaml không còn mật khẩu mặc định. Giá trị test-only chỉ để placeholder có giá trị;
            // kết nối thật do @ServiceConnection (Testcontainers) quyết định.
            "POSTGRES_PASSWORD=test-only",
            "MONGO_PASSWORD=test-only",
            "REDIS_PASSWORD=test-only"
        })
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, TestSecurityConfiguration.class, TestJwtConfiguration.class})
public @interface IntegrationTest {}
