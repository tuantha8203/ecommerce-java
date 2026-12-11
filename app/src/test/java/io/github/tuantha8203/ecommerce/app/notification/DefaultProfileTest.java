package io.github.tuantha8203.ecommerce.app.notification;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.tuantha8203.ecommerce.app.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

@IntegrationTest
class DefaultProfileTest {

    @Autowired
    NotificationSender notificationSender;

    @Test
    void usesConsoleSenderWhenNoProfileIsActive() {
        assertThat(notificationSender).isInstanceOf(ConsoleNotificationSender.class);
    }
}
