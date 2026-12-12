package io.github.tuantha8203.ecommerce.app.order.adapter.out.messaging;

import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * P46: truy cập bảng outbox.
 * - append: BẮT BUỘC trong transaction đặt hàng (MANDATORY) → đơn và sự kiện commit/rollback cùng nhau.
 * - findPending + markPublished: relay dùng. Đánh dấu TỪNG dòng (UPDATE tự commit): lỗi giữa chừng chỉ làm
 *   tối đa 1 dòng bị gửi lại, thay vì cả lô nếu gói tất cả trong một transaction.
 */
@Component
class OrderOutbox {

    private final JdbcTemplate jdbc;

    OrderOutbox(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    void append(UUID eventId, String aggregateId, String eventType, String topic, String payload) {
        jdbc.update("""
                INSERT INTO outbox (event_id, aggregate_type, aggregate_id, event_type, topic, payload)
                VALUES (?, 'Order', ?, ?, ?, ?)
                """, eventId, aggregateId, eventType, topic, payload);
    }

    /** Các dòng chưa gửi, theo đúng thứ tự ghi (id tăng dần). */
    List<OutboxEvent> findPending(int limit) {
        return jdbc.query(
                """
                SELECT id, event_id, aggregate_id, event_type, topic, payload
                FROM outbox
                WHERE published_at IS NULL
                ORDER BY id
                LIMIT ?
                """,
                (rs, rowNum) -> new OutboxEvent(
                        rs.getLong("id"),
                        rs.getObject("event_id", UUID.class),
                        rs.getString("aggregate_id"),
                        rs.getString("event_type"),
                        rs.getString("topic"),
                        rs.getString("payload")),
                limit);
    }

    void markPublished(long id) {
        jdbc.update("UPDATE outbox SET published_at = now() WHERE id = ?", id);
    }

    int countPending() {
        return jdbc.queryForObject("SELECT count(*) FROM outbox WHERE published_at IS NULL", Integer.class);
    }
}
