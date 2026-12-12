package io.github.tuantha8203.ecommerce.app.analytics;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * P44: group "analytics" đọc order.events, độc lập với group "notification".
 * P45: JSON hỏng / thiếu dữ liệu → ném lỗi "vĩnh viễn" → DLT ngay; lỗi khác (database…) → retry 3 lần → DLT;
 * message trùng → bỏ qua (OrderAnalyticsService + processed_events).
 */
@Component
class OrderAnalyticsKafkaListener {

    private static final Logger log = LoggerFactory.getLogger(OrderAnalyticsKafkaListener.class);

    private final JsonMapper json;
    private final OrderAnalyticsService analytics;

    OrderAnalyticsKafkaListener(JsonMapper json, OrderAnalyticsService analytics) {
        this.json = json;
        this.analytics = analytics;
    }

    @KafkaListener(topics = "order.events", groupId = OrderAnalyticsService.GROUP)
    void on(ConsumerRecord<String, String> record) {
        OrderCreatedPayload event = json.readValue(record.value(), OrderCreatedPayload.class);
        if (!event.isOrderCreated()) {
            return;
        }
        event.validate();
        if (analytics.handle(event)) {
            log.info(
                    "[{}] ghi nhận đơn #{}: {} {} (partition {}, offset {})",
                    OrderAnalyticsService.GROUP,
                    event.orderId(),
                    event.total(),
                    event.currency(),
                    record.partition(),
                    record.offset());
        } else {
            log.info(
                    "[{}] bỏ qua message trùng eventId {} của đơn #{} (partition {}, offset {})",
                    OrderAnalyticsService.GROUP,
                    event.eventId(),
                    event.orderId(),
                    record.partition(),
                    record.offset());
        }
    }
}
