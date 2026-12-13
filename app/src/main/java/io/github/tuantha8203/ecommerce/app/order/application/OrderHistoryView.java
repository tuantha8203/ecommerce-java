package io.github.tuantha8203.ecommerce.app.order.application;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * P49 CQRS: bản chụp PHẲNG của một đơn cho phía đọc (lịch sử đơn), sẵn để hiển thị, không cần join.
 * timeline: các mốc sự kiện; projectedAt − occurredAt = độ trễ eventual consistency của mốc đó.
 */
public record OrderHistoryView(
        Long orderId,
        String customerEmail,
        String status,
        BigDecimal subtotal,
        BigDecimal discount,
        BigDecimal total,
        String currency,
        String promoCode,
        List<Line> lines,
        List<Event> timeline,
        Instant updatedAt) {

    public record Line(Long productId, String sku, BigDecimal unitPrice, int quantity) {}

    public record Event(UUID eventId, String type, Instant occurredAt, Instant projectedAt) {}
}
