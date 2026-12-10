package io.github.tuantha8203.ecommerce.app.order.application.port.in;

import io.github.tuantha8203.ecommerce.app.order.domain.Order;

/**
 * replayed = true: đây là đơn đã tạo từ trước với cùng Idempotency-Key, KHÔNG phải đơn mới.
 */
public record PlaceOrderResult(Order order, boolean replayed) {
}