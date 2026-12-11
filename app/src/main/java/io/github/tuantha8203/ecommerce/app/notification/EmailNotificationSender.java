package io.github.tuantha8203.ecommerce.app.notification;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("prod")
public class EmailNotificationSender implements NotificationSender {

    private static final Logger log = LoggerFactory.getLogger(EmailNotificationSender.class);

    public EmailNotificationSender() {
        log.info("[LIFECYCLE 1] Constructor: Spring tạo EmailNotificationSender");
    }

    @PostConstruct
    void connect() {
        log.info("[LIFECYCLE 2] @PostConstruct: mở kết nối SMTP (giả lập)");
    }

    @Override
    public void send(String to, String message) {
        log.info("[LIFECYCLE 3] Đang dùng: [EMAIL] Gửi tới {}: {}", to, message);
    }

    @PreDestroy
    void disconnect() {
        log.info("[LIFECYCLE 4] @PreDestroy: đóng kết nối SMTP trước khi app tắt");
    }
}
