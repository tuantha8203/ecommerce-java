package io.github.tuantha8203.ecommerce.app.order.event;

import java.time.Instant;

/** P49: khách đã nhận hàng. */
public record OrderDelivered(Long orderId, String customerEmail, Instant occurredAt) implements OrderEvent {}
