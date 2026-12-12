package io.github.tuantha8203.ecommerce.app.analytics;

import io.github.tuantha8203.ecommerce.app.messaging.InvalidEventException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** P44/P45: các trường analytics cần từ message OrderCreated. Trường lạ trong JSON bị bỏ qua (tolerant reader). */
record OrderCreatedPayload(
        UUID eventId, String type, Long orderId, BigDecimal total, String currency, Instant occurredAt) {

    static final String TYPE = "OrderCreated";

    boolean isOrderCreated() {
        return TYPE.equals(type);
    }

    /** Thiếu trường bắt buộc → InvalidEventException → vào DLT ngay, không retry (thử lại cũng vẫn thiếu). */
    void validate() {
        if (eventId == null || orderId == null || total == null || currency == null || occurredAt == null) {
            throw new InvalidEventException("OrderCreated thiếu trường bắt buộc: " + this);
        }
    }
}
