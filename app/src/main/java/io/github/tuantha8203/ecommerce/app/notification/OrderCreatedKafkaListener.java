package io.github.tuantha8203.ecommerce.app.notification;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * P44: consumer group "notification" đọc order.events. P52 sẽ biến OrderCreated thành lệnh gửi email qua RabbitMQ;
 * hiện chỉ log và đếm (metric orders.created.received{group="notification"}).
 * Group riêng → nhận ĐỦ mọi message, độc lập với group "analytics" (mỗi group có offset của riêng mình).
 * Record riêng, chỉ các trường cần: không dùng chung class với producer (như hai service tách rời).
 */
@Component
class OrderCreatedKafkaListener {

    static final String GROUP = "notification";

    private static final Logger log = LoggerFactory.getLogger(OrderCreatedKafkaListener.class);

    private final JsonMapper json;
    private final Counter received;

    OrderCreatedKafkaListener(JsonMapper json, MeterRegistry meters) {
        this.json = json;
        this.received = Counter.builder("orders.created.received")
                .description("Số message OrderCreated consumer group đã nhận từ Kafka")
                .tag("group", GROUP)
                .register(meters);
    }

    @KafkaListener(topics = "order.events", groupId = GROUP)
    void on(ConsumerRecord<String, String> record) {
        OrderCreatedPayload payload = json.readValue(record.value(), OrderCreatedPayload.class);
        if (!"OrderCreated".equals(payload.type())) {
            return; // topic có nhiều loại sự kiện; group này hiện chỉ quan tâm OrderCreated
        }
        received.increment();
        log.info(
                "[{}] nhận OrderCreated của đơn #{} (key {}, partition {}, offset {})",
                GROUP,
                payload.orderId(),
                record.key(),
                record.partition(),
                record.offset());
    }

    /** Chỉ các trường group này cần. Trường lạ trong JSON bị bỏ qua (Jackson 3 mặc định không fail). */
    record OrderCreatedPayload(String type, Long orderId) {}
}
