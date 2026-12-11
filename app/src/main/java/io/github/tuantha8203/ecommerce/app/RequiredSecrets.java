package io.github.tuantha8203.ecommerce.app;

import java.util.List;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.Environment;
import org.springframework.util.StringUtils;

/**
 * P39: dừng app NGAY khi thiếu mật khẩu.
 * Không có bước này, Binder của Spring Boot giữ nguyên chuỗi "${POSTGRES_PASSWORD}" làm mật khẩu
 * và app chỉ hỏng ở lần kết nối đầu với "password authentication failed", khó đoán nguyên nhân.
 * Chạy trước refresh: chưa bean nào được tạo, chưa kết nối nào được mở.
 * Chỉ in TÊN biến, không bao giờ in giá trị.
 */
public final class RequiredSecrets implements ApplicationContextInitializer<ConfigurableApplicationContext> {

    static final List<String> KEYS = List.of("POSTGRES_PASSWORD", "MONGO_PASSWORD", "REDIS_PASSWORD");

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
