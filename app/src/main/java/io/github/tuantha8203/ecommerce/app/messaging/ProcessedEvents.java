package io.github.tuantha8203.ecommerce.app.messaging;

import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * P45: consumer idempotent. Kafka giao message "ít nhất một lần" (at-least-once): app chết sau khi xử lý
 * nhưng trước khi commit offset, rebalance, producer gửi lại… đều làm message đến LẦN NỮA.
 * Mỗi group ghi lại eventId đã xử lý; gặp lại thì bỏ qua.
 *
 * MANDATORY: bắt buộc chạy TRONG transaction của công việc thật. Công việc lỗi → rollback luôn dấu "đã xử lý"
 * → lần retry chạy lại được. Đánh dấu ở transaction riêng thì công việc lỗi sẽ để lại dấu, message bị bỏ qua mãi.
 */
@Component
public class ProcessedEvents {

    private final JdbcTemplate jdbc;

    public ProcessedEvents(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * @return true nếu đây là lần ĐẦU group thấy eventId này (vừa được đánh dấu, cứ xử lý);
     *     false nếu group đã xử lý nó rồi (message trùng, bỏ qua).
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean markProcessed(String consumerGroup, UUID eventId) {
        // ON CONFLICT DO NOTHING: trùng khoá chính thì không lỗi, chỉ trả về 0 dòng.
        // Hai consumer cùng group xử lý cùng message cùng lúc: dòng thứ hai chờ dòng thứ nhất commit rồi trả 0.
        int inserted = jdbc.update(
                "INSERT INTO processed_events (consumer_group, event_id) VALUES (?, ?) ON CONFLICT DO NOTHING",
                consumerGroup,
                eventId);
        return inserted == 1;
    }
}
