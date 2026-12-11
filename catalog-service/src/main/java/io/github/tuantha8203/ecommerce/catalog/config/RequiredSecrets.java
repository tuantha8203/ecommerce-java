package io.github.tuantha8203.ecommerce.catalog.config;

import java.util.List;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.Environment;
import org.springframework.util.StringUtils;

/**
 * P39, bản của catalog-service: dừng app NGAY khi thiếu mật khẩu, thay vì để Binder giữ nguyên chuỗi "${…}"
 * rồi hỏng ở lần kết nối đầu. Chỉ in TÊN biến, không bao giờ in giá trị.
 */
public final class RequiredSecrets implements ApplicationContextInitializer<ConfigurableApplicationContext> {

    static final List<String> KEYS = List.of("CATALOG_MONGO_PASSWORD", "REDIS_PASSWORD");

    @Override
    public void initialize(ConfigurableApplicationContext context) {
        check(context.getEnvironment());
    }

    static void check(Environment env) {
        List<String> missing = KEYS.stream()
                .filter(key -> !StringUtils.hasText(env.getProperty(key)))
                .toList();
        if (!missing.isEmpty()) {
            throw new IllegalStateException("Thiếu secret bắt buộc: " + missing
                    + ". Dev: cp .env.example .env ở gốc repo. Môi trường khác: đặt biến môi trường.");
        }
    }
}
