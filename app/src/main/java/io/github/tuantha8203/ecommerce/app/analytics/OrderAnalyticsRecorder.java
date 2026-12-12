package io.github.tuantha8203.ecommerce.app.analytics;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * P45: ghi read model order_analytics (một sự kiện = một dòng). Tách riêng để test giả lập lỗi database tạm thời
 * đúng chỗ này (lỗi phải được retry 3 lần rồi vào DLT).
 */
@Component
class OrderAnalyticsRecorder {

    private final JdbcTemplate jdbc;

    OrderAnalyticsRecorder(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    void record(OrderCreatedPayload event) {
        jdbc.update(
                "INSERT INTO order_analytics (event_id, order_id, total, currency, occurred_at) VALUES (?, ?, ?, ?, ?)",
                event.eventId(),
                event.orderId(),
                event.total(),
                event.currency(),
                // Driver PostgreSQL nhận OffsetDateTime cho TIMESTAMPTZ, không nhận Instant trực tiếp
                OffsetDateTime.ofInstant(event.occurredAt(), ZoneOffset.UTC));
    }
}
