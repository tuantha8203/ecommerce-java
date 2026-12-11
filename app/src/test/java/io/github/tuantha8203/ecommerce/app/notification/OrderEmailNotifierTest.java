package io.github.tuantha8203.ecommerce.app.notification;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import io.github.tuantha8203.ecommerce.app.order.event.OrderCancelled;
import io.github.tuantha8203.ecommerce.app.order.event.OrderCreated;
import io.github.tuantha8203.ecommerce.app.order.event.OrderPaid;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Nội dung email theo từng sự kiện. Không Spring: gọi thẳng method của listener.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("OrderEmailNotifier")
class OrderEmailNotifierTest {

    // 02:30:15 UTC = 09:30:15 giờ Việt Nam
    private static final Instant AT = Instant.parse("2026-12-10T02:30:15Z");
    private static final Clock CLOCK = Clock.fixed(Instant.EPOCH, ZoneId.of("Asia/Ho_Chi_Minh"));

    @Mock
    NotificationSender sender;

    OrderEmailNotifier notifier;

    @BeforeEach
    void setUp() {
        notifier = new OrderEmailNotifier(sender, CLOCK);
    }

    @Test
    @DisplayName("OrderCreated: báo đặt hàng, tổng tiền và thời điểm XẢY RA theo giờ Việt Nam")
    void createdEmail() {
        notifier.onCreated(new OrderCreated(41L, "a@example.com", new BigDecimal("405000"), "VND", AT));

        verify(sender)
                .send("a@example.com", "Đơn hàng #41 đã được đặt lúc 2026-12-10 09:30:15. Tổng thanh toán: 405000 VND");
        verifyNoMoreInteractions(sender);
    }

    @Test
    @DisplayName("OrderPaid và OrderCancelled: nội dung tương ứng")
    void paidAndCancelledEmails() {
        notifier.onPaid(new OrderPaid(41L, "a@example.com", new BigDecimal("405000"), "VND", "COD", AT));
        notifier.onCancelled(new OrderCancelled(41L, "a@example.com", AT));

        verify(sender).send("a@example.com", "Đơn hàng #41 đã được thanh toán (COD) lúc 2026-12-10 09:30:15");
        verify(sender).send("a@example.com", "Đơn hàng #41 đã bị huỷ lúc 2026-12-10 09:30:15");
    }

    @Test
    @DisplayName("gửi lỗi: KHÔNG ném ra ngoài (đơn đã commit, không được biến thành lỗi của request)")
    void sendFailureIsSwallowed() {
        doThrow(new IllegalStateException("SMTP sập")).when(sender).send(anyString(), anyString());

        notifier.onCancelled(new OrderCancelled(41L, "a@example.com", AT)); // không ném

        verify(sender).send(anyString(), anyString());
    }
}
