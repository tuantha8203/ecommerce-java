package io.github.tuantha8203.ecommerce.app.order.adapter.out.messaging;

import io.github.tuantha8203.ecommerce.app.order.event.OrderCreated;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import tools.jackson.databind.json.JsonMapper;

/**
 * P46: thay OrderEventsKafkaPublisher (P44 gửi Kafka SAU commit → dual write, app chết là mất sự kiện).
 * BEFORE_COMMIT: chạy ngay TRƯỚC khi commit, vẫn BÊN TRONG transaction đặt hàng → INSERT outbox commit/rollback
 * cùng đơn; INSERT lỗi thì cả transaction rollback (không có đơn mà thiếu sự kiện).
 * Phát sự kiện khi không có transaction → listener không chạy (giống mọi @TransactionalEventListener, P31).
 * eventId sinh ở đây và LƯU lại: relay gửi lại bao nhiêu lần cũng cùng eventId → consumer P45 nhận ra bản trùng.
 */
@Component
class OrderOutboxWriter {

    private final OrderOutbox outbox;
    private final JsonMapper json;

    OrderOutboxWriter(OrderOutbox outbox, JsonMapper json) {
        this.outbox = outbox;
        this.json = json;
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    void on(OrderCreated event) {
        OrderCreatedMessage message = OrderCreatedMessage.from(event);
        outbox.append(
                message.eventId(),
                String.valueOf(event.orderId()),
                OrderCreatedMessage.TYPE,
                OrderEventsTopicConfig.ORDER_EVENTS,
                json.writeValueAsString(message));
    }
}
