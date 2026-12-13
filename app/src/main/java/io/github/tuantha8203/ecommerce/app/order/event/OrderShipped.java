package io.github.tuantha8203.ecommerce.app.order.event;

import java.time.Instant;

/** P49: đơn đã giao cho đơn vị vận chuyển (hàng rời kho). */
public record OrderShipped(Long orderId, String customerEmail, Instant occurredAt) implements OrderEvent {}
