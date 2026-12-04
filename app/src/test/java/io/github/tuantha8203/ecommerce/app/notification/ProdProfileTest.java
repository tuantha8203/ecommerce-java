package io.github.tuantha8203.ecommerce.app.notification;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("prod")
class ProdProfileTest {

    @Autowired
    NotificationSender notificationSender;

    @Test
    void usesEmailSenderWhenProdProfileIsActive() {
        assertThat(notificationSender).isInstanceOf(EmailNotificationSender.class);
    }
}