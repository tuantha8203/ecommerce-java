package io.github.tuantha8203.ecommerce.app.order.adapter.out.messaging;

import java.time.Instant;
import java.util.UUID;

/**
 * P49: HỢP ĐỒNG "đơn X vừa đổi trạng thái lúc T" trên order.events (OrderPaid, OrderCancelled, OrderShipped,
 * OrderDelivered). Kiểu "báo tin": không dữ liệu cá nhân, không số tiền; ai cần chi tiết thì hỏi bên sở hữu đơn.
 */
record OrderStatusMessage(UUID eventId, String type, Long orderId, Instant occurredAt) implements OrderEventsMessage {

    static OrderStatusMessage of(String type, Long orderId, Instant occurredAt) {
        return new OrderStatusMessage(UUID.randomUUID(), type, orderId, occurredAt);
    }
}
