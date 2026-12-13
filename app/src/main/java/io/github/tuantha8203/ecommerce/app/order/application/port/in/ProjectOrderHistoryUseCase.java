package io.github.tuantha8203.ecommerce.app.order.application.port.in;

import java.time.Instant;
import java.util.UUID;

/** Port vào (P49): một sự kiện của đơn vừa tới (từ Kafka) → cập nhật read model. */
public interface ProjectOrderHistoryUseCase {

    void project(UUID eventId, String type, Long orderId, Instant occurredAt);
}
