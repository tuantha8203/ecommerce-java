package io.github.tuantha8203.ecommerce.app.order.event;

import java.math.BigDecimal;
import java.time.Instant;

public record OrderCreated(Long orderId, String customerEmail, BigDecimal total, String currency,
                           Instant occurredAt) implements OrderEvent {
}