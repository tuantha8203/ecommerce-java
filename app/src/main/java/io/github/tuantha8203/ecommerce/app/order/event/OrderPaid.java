package io.github.tuantha8203.ecommerce.app.order.event;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * paymentMethod: mã phương thức (COD, FAKE_CARD…) hoặc MANUAL khi admin xác nhận thủ công.
 */
public record OrderPaid(
        Long orderId,
        String customerEmail,
        BigDecimal amount,
        String currency,
        String paymentMethod,
        Instant occurredAt)
        implements OrderEvent {}
