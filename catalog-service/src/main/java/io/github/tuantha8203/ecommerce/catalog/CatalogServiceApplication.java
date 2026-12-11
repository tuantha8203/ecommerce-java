package io.github.tuantha8203.ecommerce.catalog;

import io.github.tuantha8203.ecommerce.catalog.config.RequiredSecrets;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * P40: catalog tách khỏi monolith theo Strangler Fig. Database riêng (MongoDB "catalog"), cổng riêng (8081).
 * Monolith tra cứu sản phẩm qua HTTP; client gọi thẳng /api/v1/products cho tới khi có gateway (P42).
 */
@SpringBootApplication
public class CatalogServiceApplication {

    public static void main(String[] args) {
        SpringApplication app = new SpringApplication(CatalogServiceApplication.class);
        app.addInitializers(new RequiredSecrets()); // P39: thiếu mật khẩu → dừng trước khi tạo bean
        app.run(args);
    }
}
