package io.github.tuantha8203.ecommerce.app;

import io.github.tuantha8203.ecommerce.app.order.OrderConfirmationService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class EcommerceApplication {
    public static void main(String[] args) {
        SpringApplication.run(EcommerceApplication.class, args);
    }

    /**
     * Chạy một lần sau khi container khởi động xong: giả lập xác nhận một đơn hàng.
     */
    @Bean
    CommandLineRunner demo(OrderConfirmationService orderConfirmationService) {
        return args -> orderConfirmationService.confirm("ORD-001", "khach@example.com");
    }
}
