package io.github.tuantha8203.ecommerce.app.order.event;

import java.time.Instant;

public record OrderCancelled(Long orderId, String customerEmail, Instant occurredAt) implements OrderEvent {}
