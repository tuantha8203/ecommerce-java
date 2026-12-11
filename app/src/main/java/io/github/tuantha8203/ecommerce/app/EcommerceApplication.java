package io.github.tuantha8203.ecommerce.app;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class EcommerceApplication {

    public static void main(String[] args) {
        SpringApplication app = new SpringApplication(EcommerceApplication.class);
        app.addInitializers(new RequiredSecrets());   // P39: thiếu mật khẩu → dừng trước khi tạo bean
        app.run(args);
    }
}