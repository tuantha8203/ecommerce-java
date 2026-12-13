package io.github.tuantha8203.ecommerce.app.order.adapter.in.messaging;

import io.github.tuantha8203.ecommerce.app.messaging.InvalidEventException;
import io.github.tuantha8203.ecommerce.app.order.application.port.in.ProjectOrderHistoryUseCase;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * P49 CQRS: group "order-history" đọc order.events → cập nhật read model. Group riêng → offset riêng, đọc lại từ đầu
 * được để dựng lại read model. Không cần processed_events: read model tự idempotent (bản chụp + timeline theo eventId).
 * Độ trễ eventual consistency = lúc project xong − occurredAt → Timer order.history.projection.lag (p50/p95/p99).
 */
@Component
class OrderHistoryKafkaListener {

    static final String GROUP = "order-history";
    static final String LAG_METRIC = "order.history.projection.lag";

    private static final Set<String> TYPES =
            Set.of("OrderCreated", "OrderPaid", "OrderCancelled", "OrderShipped", "OrderDelivered");
    private static final Logger log = LoggerFactory.getLogger(OrderHistoryKafkaListener.class);

    private final JsonMapper json;
    private final ProjectOrderHistoryUseCase projector;
    private final Clock clock;
    private final Timer lag;

    OrderHistoryKafkaListener(
            JsonMapper json, ProjectOrderHistoryUseCase projector, Clock clock, MeterRegistry meters) {
        this.json = json;
        this.projector = projector;
        this.clock = clock;
        this.lag = Timer.builder(LAG_METRIC)
                .description("Độ trễ từ lúc sự kiện xảy ra tới lúc read model lịch sử đơn cập nhật xong")
                .publishPercentiles(0.5, 0.95, 0.99)
                .register(meters);
    }

    @KafkaListener(topics = "order.events", groupId = GROUP)
    void on(ConsumerRecord<String, String> record) {
        var event = json.readValue(record.value(), OrderChange.class);
        if (event.type() == null || !TYPES.contains(event.type())) {
            return; // loại sự kiện group này không quan tâm
        }
        if (event.eventId() == null || event.orderId() == null || event.occurredAt() == null) {
            throw new InvalidEventException("Sự kiện đơn thiếu eventId, orderId hoặc occurredAt: " + event);
        }
        projector.project(event.eventId(), event.type(), event.orderId(), event.occurredAt());
        Duration delay = Duration.between(event.occurredAt(), clock.instant());
        lag.record(delay);
        log.debug("[{}] đơn #{}: {} → read model sau {} ms", GROUP, event.orderId(), event.type(), delay.toMillis());
    }

    /** Chỉ các trường group này cần (OrderCreated có thêm total/currency: bỏ qua). */
    record OrderChange(UUID eventId, String type, Long orderId, Instant occurredAt) {}
}
