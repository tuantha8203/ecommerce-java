package io.github.tuantha8203.ecommerce.app.notification;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class DefaultProfileTest {

    @Autowired
    NotificationSender notificationSender;

    @Test
    void usesConsoleSenderWhenNoProfileIsActive() {
        assertThat(notificationSender).isInstanceOf(ConsoleNotificationSender.class);
    }
}