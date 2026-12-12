package io.github.tuantha8203.ecommerce.app.analytics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.DistributionSummary;
import io.micrometer.core.instrument.MeterRegistry;
import java.math.BigDecimal;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * P44: consumer group "analytics" đọc CÙNG topic order.events, độc lập với group "notification":
 * cả hai nhận đủ mọi message. Đếm số đơn và cộng doanh thu (metric orders.created.received{group="analytics"},
 * orders.revenue). Module analytics KHÔNG phụ thuộc module order: chỉ biết topic và hình dạng JSON.
 */
@Component
class OrderAnalyticsKafkaListener {

    static final String GROUP = "analytics";

    private static final Logger log = LoggerFactory.getLogger(OrderAnalyticsKafkaListener.class);

    private final JsonMapper json;
    private final Counter received;
    private final DistributionSummary revenue;

    OrderAnalyticsKafkaListener(JsonMapper json, MeterRegistry meters) {
        this.json = json;
        this.received = Counter.builder("orders.created.received")
                .description("Số message OrderCreated consumer group đã nhận từ Kafka")
                .tag("group", GROUP)
                .register(meters);
        this.revenue = DistributionSummary.builder("orders.revenue")
                .description("Giá trị các đơn hàng đã tạo (VND)")
                .baseUnit("VND")
                .register(meters);
    }

    @KafkaListener(topics = "order.events", groupId = GROUP)
    void on(ConsumerRecord<String, String> record) {
        OrderCreatedPayload payload = json.readValue(record.value(), OrderCreatedPayload.class);
        if (!"OrderCreated".equals(payload.type())) {
            return;
        }
        received.increment();
        revenue.record(payload.total().doubleValue());
        log.info(
                "[{}] nhận OrderCreated của đơn #{}: {} {} (partition {}, offset {})",
                GROUP,
                payload.orderId(),
                payload.total(),
                payload.currency(),
                record.partition(),
                record.offset());
    }

    record OrderCreatedPayload(String type, Long orderId, BigDecimal total, String currency) {}
}
