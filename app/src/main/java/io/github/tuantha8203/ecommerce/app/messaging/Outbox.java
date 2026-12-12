package io.github.tuantha8203.ecommerce.app.messaging;

import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/**
 * P46: bảng outbox. P47a: chuyển từ module order sang messaging để MỌI module (order, inventory, payment)
 * gửi sự kiện / lệnh một cách tin cậy: ghi vào đây CÙNG transaction với nghiệp vụ, OutboxRelay gửi lên Kafka sau.
 * - append: BẮT BUỘC trong transaction của nghiệp vụ (MANDATORY).
 * - findPending + markPublished: chỉ relay dùng. Đánh dấu TỪNG dòng: lỗi giữa chừng chỉ làm tối đa 1 dòng bị gửi lại.
 */
@Component
public class Outbox {

    private final JdbcTemplate jdbc;
    private final JsonMapper json;

    public Outbox(JdbcTemplate jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    /**
     * @param eventId định danh message, cũng phải nằm trong payload (consumer dùng để chống trùng)
     * @param aggregateId key Kafka (vd. orderId): mọi message cùng key vào cùng partition, giữ thứ tự
     * @param message object sẽ được chuyển thành JSON
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void append(
            UUID eventId, String aggregateType, String aggregateId, String eventType, String topic, Object message) {
        jdbc.update("""
                INSERT INTO outbox (event_id, aggregate_type, aggregate_id, event_type, topic, payload)
                VALUES (?, ?, ?, ?, ?, ?)
                """, eventId, aggregateType, aggregateId, eventType, topic, json.writeValueAsString(message));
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
