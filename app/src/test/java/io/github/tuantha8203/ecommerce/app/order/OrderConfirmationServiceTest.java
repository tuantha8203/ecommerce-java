package io.github.tuantha8203.ecommerce.app.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import io.github.tuantha8203.ecommerce.app.notification.NotificationSender;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
@DisplayName("OrderConfirmationService")
class OrderConfirmationServiceTest {

    // 02:30:15 UTC = 09:30:15 giờ Việt Nam. Thời gian cố định nên kết quả luôn biết trước.
    private static final Clock FIXED_CLOCK = Clock.fixed(Instant.parse("2026-12-04T02:30:15Z"), ZoneId.of("Asia/Ho_Chi_Minh"));

    @Mock
    NotificationSender notificationSender;

    @Captor
    ArgumentCaptor<String> messageCaptor;

    OrderConfirmationService service;

    @BeforeEach
    void setUp() {
        service = new OrderConfirmationService(notificationSender, FIXED_CLOCK);
    }

    @Test
    @DisplayName("gửi đúng một thông báo với nội dung chính xác tới email khách")
    void sendsExactConfirmationToCustomer() {
        service.confirm("ORD-001", "khach@example.com");

        verify(notificationSender).send("khach@example.com", "Đơn hàng ORD-001 đã được xác nhận lúc 2026-12-04T09:30:15");
        verifyNoMoreInteractions(notificationSender);
    }

    @Test
    @DisplayName("nội dung chứa mã đơn và thời điểm lấy từ Clock")
    void messageContainsOrderIdAndTimeFromClock() {
        service.confirm("ORD-002", "a@example.com");

        verify(notificationSender).send(eq("a@example.com"), messageCaptor.capture());
        assertThat(messageCaptor.getValue()).contains("ORD-002").endsWith("09:30:15");
    }
}