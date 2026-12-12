package io.github.tuantha8203.ecommerce.app.analytics;

import io.github.tuantha8203.ecommerce.app.messaging.ProcessedEvents;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.DistributionSummary;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * P45: xử lý OrderCreated của group "analytics" một cách idempotent.
 * MỘT transaction: đánh dấu eventId + ghi order_analytics. Ghi lỗi → rollback cả dấu → error handler retry được.
 */
@Service
class OrderAnalyticsService {

    static final String GROUP = "analytics";

    private final ProcessedEvents processedEvents;
    private final OrderAnalyticsRecorder recorder;
    private final Counter received;
    private final Counter duplicates;
    private final DistributionSummary revenue;

    OrderAnalyticsService(ProcessedEvents processedEvents, OrderAnalyticsRecorder recorder, MeterRegistry meters) {
        this.processedEvents = processedEvents;
        this.recorder = recorder;
        this.received = Counter.builder("orders.created.received")
                .description("Số message OrderCreated consumer group đã xử lý")
                .tag("group", GROUP)
                .register(meters);
        this.duplicates = Counter.builder("orders.created.duplicates")
                .description("Số message OrderCreated trùng (cùng eventId) bị bỏ qua")
                .tag("group", GROUP)
                .register(meters);
        this.revenue = DistributionSummary.builder("orders.revenue")
                .description("Giá trị các đơn hàng đã tạo (VND)")
                .baseUnit("VND")
                .register(meters);
    }

    /** @return true nếu đã xử lý; false nếu là message trùng (đã bỏ qua). */
    @Transactional
    public boolean handle(OrderCreatedPayload event) {
        if (!processedEvents.markProcessed(GROUP, event.eventId())) {
            duplicates.increment();
            return false;
        }
        recorder.record(event);
        received.increment();
        revenue.record(event.total().doubleValue());
        return true;
    }
}
