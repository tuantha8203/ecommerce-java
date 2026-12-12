package io.github.tuantha8203.ecommerce.app.notification;

import io.github.tuantha8203.ecommerce.app.messaging.ProcessedEvents;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * P45: xử lý OrderCreated của group "notification" một cách idempotent. Hiện chỉ đếm; P52 sẽ đẩy lệnh gửi email
 * vào RabbitMQ ngay trong transaction này. Message trùng mà không chặn → khách nhận 2 email.
 */
@Service
class OrderCreatedNotificationService {

    static final String GROUP = "notification";

    private final ProcessedEvents processedEvents;
    private final Counter received;
    private final Counter duplicates;

    OrderCreatedNotificationService(ProcessedEvents processedEvents, MeterRegistry meters) {
        this.processedEvents = processedEvents;
        this.received = Counter.builder("orders.created.received")
                .description("Số message OrderCreated consumer group đã xử lý")
                .tag("group", GROUP)
                .register(meters);
        this.duplicates = Counter.builder("orders.created.duplicates")
                .description("Số message OrderCreated trùng (cùng eventId) bị bỏ qua")
                .tag("group", GROUP)
                .register(meters);
    }

    /** @return true nếu đã xử lý; false nếu là message trùng (đã bỏ qua). */
    @Transactional
    public boolean handle(UUID eventId) {
        if (!processedEvents.markProcessed(GROUP, eventId)) {
            duplicates.increment();
            return false;
        }
        received.increment();
        return true;
    }
}
