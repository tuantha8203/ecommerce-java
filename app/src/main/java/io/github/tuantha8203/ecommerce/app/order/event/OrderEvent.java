package io.github.tuantha8203.ecommerce.app.order.event;

import java.time.Instant;

/**
 * Một việc ĐÃ XẢY RA với đơn hàng (thì quá khứ). Bất biến, chỉ chứa kiểu đơn giản:
 * bên nhận không cần (và không được) biết domain Order hay Money.
 * sealed: danh sách sự kiện là đóng, switch theo OrderEvent được trình biên dịch kiểm tra đủ trường hợp.
 */
public sealed interface OrderEvent permits OrderCreated, OrderPaid, OrderCancelled, OrderShipped, OrderDelivered {
    Long orderId();

    String customerEmail();

    Instant occurredAt();
}
