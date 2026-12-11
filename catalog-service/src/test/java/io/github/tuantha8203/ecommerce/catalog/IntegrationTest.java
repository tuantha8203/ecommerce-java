package io.github.tuantha8203.ecommerce.catalog;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;

/**
 * Integration test của catalog-service: MongoDB, Redis, LocalStack trong container (không có PostgreSQL).
 * Mọi test class dùng CÙNG cấu hình → Spring tái sử dụng một context, cả lần chạy chỉ khởi động mỗi container một lần.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@SpringBootTest(
        properties = {
            // Giá trị test-only chỉ để placeholder có giá trị; kết nối thật do @ServiceConnection quyết định.
            "CATALOG_MONGO_PASSWORD=test-only",
            "REDIS_PASSWORD=test-only"
        })
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, TestSecurityConfiguration.class, TestJwtConfiguration.class})
public @interface IntegrationTest {}
