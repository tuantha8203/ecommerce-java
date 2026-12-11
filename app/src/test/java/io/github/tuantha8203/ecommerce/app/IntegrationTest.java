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
 * app.security.*: mật khẩu CHỈ dùng cho test (không phải secret); SecurityRulesTest đăng nhập bằng chúng.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@SpringBootTest(properties = {"spring.jpa.properties.hibernate.generate_statistics=true", "orders.expiry.cron=-", "app.security.admin-password=" + IntegrationTest.ADMIN_PASSWORD, "app.security.customer-password=" + IntegrationTest.CUSTOMER_PASSWORD})
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, TestSecurityConfiguration.class})
public @interface IntegrationTest {

    String ADMIN_PASSWORD = "admin-test-pw";
    String CUSTOMER_PASSWORD = "customer-test-pw";
}