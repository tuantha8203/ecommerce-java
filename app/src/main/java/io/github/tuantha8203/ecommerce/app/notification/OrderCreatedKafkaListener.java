package io.github.tuantha8203.ecommerce.app.notification;

import io.github.tuantha8203.ecommerce.app.messaging.InvalidEventException;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * P44: group "notification" đọc order.events, độc lập với group "analytics".
 * P45: thiếu dữ liệu → InvalidEventException → DLT ngay; message trùng → bỏ qua (processed_events).
 */
@Component
class OrderCreatedKafkaListener {

    private static final Logger log = LoggerFactory.getLogger(OrderCreatedKafkaListener.class);

    private final JsonMapper json;
    private final OrderCreatedNotificationService notifications;

    OrderCreatedKafkaListener(JsonMapper json, OrderCreatedNotificationService notifications) {
        this.json = json;
        this.notifications = notifications;
    }

    @KafkaListener(topics = "order.events", groupId = OrderCreatedNotificationService.GROUP)
    void on(ConsumerRecord<String, String> record) {
        OrderCreatedPayload payload = json.readValue(record.value(), OrderCreatedPayload.class);
        if (!"OrderCreated".equals(payload.type())) {
            return; // topic có nhiều loại sự kiện; group này hiện chỉ quan tâm OrderCreated
        }
        if (payload.eventId() == null || payload.orderId() == null) {
            throw new InvalidEventException("OrderCreated thiếu eventId hoặc orderId: " + payload);
        }
        if (notifications.handle(payload.eventId())) {
            log.info(
                    "[{}] nhận OrderCreated của đơn #{} (key {}, partition {}, offset {})",
                    OrderCreatedNotificationService.GROUP,
                    payload.orderId(),
                    record.key(),
                    record.partition(),
                    record.offset());
        } else {
            log.info(
                    "[{}] bỏ qua message trùng eventId {} của đơn #{}",
                    OrderCreatedNotificationService.GROUP,
                    payload.eventId(),
                    payload.orderId());
        }
    }

    /** Chỉ các trường group này cần. Trường lạ trong JSON bị bỏ qua (Jackson 3 mặc định không fail). */
    record OrderCreatedPayload(UUID eventId, String type, Long orderId) {}
}
