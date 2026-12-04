package io.github.tuantha8203.ecommerce.app.order;

import io.github.tuantha8203.ecommerce.app.notification.NotificationSender;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

import org.springframework.stereotype.Service;

@Service
public class OrderConfirmationService {

    private final NotificationSender notificationSender;
    private final Clock clock;

    // Constructor injection: Spring tự truyền bean phù hợp vào, class không tự new gì cả
    public OrderConfirmationService(NotificationSender notificationSender, Clock clock) {
        this.notificationSender = notificationSender;
        this.clock = clock;
    }

    public void confirm(String orderId, String customerEmail) {
        LocalDateTime now = LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
        notificationSender.send(customerEmail, "Đơn hàng %s đã được xác nhận lúc %s".formatted(orderId, now));
    }
}