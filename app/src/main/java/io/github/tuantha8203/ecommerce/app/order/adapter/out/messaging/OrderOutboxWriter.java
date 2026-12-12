package io.github.tuantha8203.ecommerce.app.order.adapter.out.messaging;

import io.github.tuantha8203.ecommerce.app.messaging.Outbox;
import io.github.tuantha8203.ecommerce.app.order.event.OrderCreated;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * P46: OrderCreated vào outbox ngay TRƯỚC commit, vẫn BÊN TRONG transaction đặt hàng → commit/rollback cùng đơn.
 * Không có transaction → không chạy (như mọi @TransactionalEventListener, P31).
 * eventId sinh ở đây và LƯU lại: relay gửi lại bao nhiêu lần cũng cùng eventId → consumer P45 nhận ra bản trùng.
 */
@Component
class OrderOutboxWriter {

    private final Outbox outbox;

    OrderOutboxWriter(Outbox outbox) {
        this.outbox = outbox;
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    void on(OrderCreated event) {
        OrderCreatedMessage message = OrderCreatedMessage.from(event);
        outbox.append(
                message.eventId(),
                "Order",
                String.valueOf(event.orderId()),
                OrderCreatedMessage.TYPE,
                OrderEventsTopicConfig.ORDER_EVENTS,
                message);
    }
}
