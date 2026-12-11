package io.github.tuantha8203.ecommerce.app.notification;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.tuantha8203.ecommerce.app.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ActiveProfiles;

@IntegrationTest
@ActiveProfiles("prod")
class ProdProfileTest {

    @Autowired
    NotificationSender notificationSender;

    @Test
    void usesEmailSenderWhenProdProfileIsActive() {
        assertThat(notificationSender).isInstanceOf(EmailNotificationSender.class);
    }
}
