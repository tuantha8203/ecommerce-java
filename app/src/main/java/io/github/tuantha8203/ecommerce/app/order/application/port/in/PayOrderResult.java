package io.github.tuantha8203.ecommerce.app.order.application.port.in;

import io.github.tuantha8203.ecommerce.app.order.domain.Order;

public record PayOrderResult(Order order, Long paymentId, String paymentMethod, String paymentStatus, String message) {
}