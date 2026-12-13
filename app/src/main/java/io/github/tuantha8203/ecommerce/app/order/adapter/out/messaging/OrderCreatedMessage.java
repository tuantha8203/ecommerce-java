package io.github.tuantha8203.ecommerce.app.order.adapter.out.messaging;

import io.github.tuantha8203.ecommerce.app.order.event.OrderCreated;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * P44: HỢP ĐỒNG của message OrderCreated trên topic order.events (JSON). Tách khỏi sự kiện nội bộ OrderCreated:
 * order sửa sự kiện nội bộ không làm vỡ consumer.
 * - eventId: định danh duy nhất của message, để consumer bỏ qua message trùng (P45).
 * - type: một topic chứa nhiều loại sự kiện (OrderCreated, OrderPaid…), consumer dựa vào đây để biết cách đọc.
 * - KHÔNG có customerEmail: dữ liệu cá nhân, mọi consumer của topic đều đọc được. Chỉ gửi thứ consumer cần.
 */
record OrderCreatedMessage(
        UUID eventId, String type, Long orderId, BigDecimal total, String currency, Instant occurredAt)
        implements OrderEventsMessage {

    static final String TYPE = "OrderCreated";

    static OrderCreatedMessage from(OrderCreated event) {
        return new OrderCreatedMessage(
                UUID.randomUUID(), TYPE, event.orderId(), event.total(), event.currency(), event.occurredAt());
    }
}
