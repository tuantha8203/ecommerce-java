package io.github.tuantha8203.ecommerce.app.order;

import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

/**
 * Giả lập xác nhận một đơn hàng khi app khởi động (demo từ P03).
 */
@Component
class OrderConfirmationDemo implements CommandLineRunner {

    private final OrderConfirmationService orderConfirmationService;

    OrderConfirmationDemo(OrderConfirmationService orderConfirmationService) {
        this.orderConfirmationService = orderConfirmationService;
    }

    @Override
    public void run(String... args) {
        orderConfirmationService.confirm("ORD-001", "khach@example.com");
    }
}