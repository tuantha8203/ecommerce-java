package io.github.tuantha8203.ecommerce.app.order.adapter.out.messaging;

import io.github.tuantha8203.ecommerce.app.messaging.Outbox;
import io.github.tuantha8203.ecommerce.app.order.event.OrderCancelled;
import io.github.tuantha8203.ecommerce.app.order.event.OrderCreated;
import io.github.tuantha8203.ecommerce.app.order.event.OrderDelivered;
import io.github.tuantha8203.ecommerce.app.order.event.OrderEvent;
import io.github.tuantha8203.ecommerce.app.order.event.OrderPaid;
import io.github.tuantha8203.ecommerce.app.order.event.OrderShipped;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * P46: sự kiện vào outbox ngay TRƯỚC commit, vẫn BÊN TRONG transaction → commit/rollback cùng thay đổi của đơn.
 * Không có transaction → không chạy (như mọi @TransactionalEventListener, P31).
 * eventId sinh ở đây và LƯU lại: relay gửi lại bao nhiêu lần cũng cùng eventId → consumer P45 nhận ra bản trùng.
 * P49: mọi sự kiện vòng đời đều lên order.events. switch KHÔNG có default trên sealed OrderEvent: thêm sự kiện mới
 * mà quên ở đây thì không biên dịch được.
 */
@Component
class OrderOutboxWriter {

    private final Outbox outbox;

    OrderOutboxWriter(Outbox outbox) {
        this.outbox = outbox;
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    void on(OrderEvent event) {
        OrderEventsMessage message = switch (event) {
            case OrderCreated created -> OrderCreatedMessage.from(created);
            case OrderPaid paid -> OrderStatusMessage.of("OrderPaid", paid.orderId(), paid.occurredAt());
            case OrderCancelled cancelled ->
                OrderStatusMessage.of("OrderCancelled", cancelled.orderId(), cancelled.occurredAt());
            case OrderShipped shipped -> OrderStatusMessage.of("OrderShipped", shipped.orderId(), shipped.occurredAt());
            case OrderDelivered delivered ->
                OrderStatusMessage.of("OrderDelivered", delivered.orderId(), delivered.occurredAt());
        };
        outbox.append(
                message.eventId(),
                "Order",
                String.valueOf(event.orderId()),
                message.type(),
                OrderEventsTopicConfig.ORDER_EVENTS,
                message);
    }
}
