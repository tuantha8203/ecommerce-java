package io.github.tuantha8203.ecommerce.app.order.adapter.in.messaging;

import io.github.tuantha8203.ecommerce.app.messaging.InvalidEventException;
import io.github.tuantha8203.ecommerce.app.order.application.port.in.CheckoutSagaUseCase;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * P47: adapter vào của orchestrator. Group "order-saga" đọc inventory.events → CheckoutSagaUseCase.
 * Không cần processed_events: saga tự idempotent (transition có điều kiện).
 */
@Component
class InventoryEventsKafkaListener {

    static final String GROUP = "order-saga";
    static final String INVENTORY_EVENTS = "inventory.events";

    private static final Logger log = LoggerFactory.getLogger(InventoryEventsKafkaListener.class);

    private final JsonMapper json;
    private final CheckoutSagaUseCase saga;

    InventoryEventsKafkaListener(JsonMapper json, CheckoutSagaUseCase saga) {
        this.json = json;
        this.saga = saga;
    }

    @KafkaListener(topics = INVENTORY_EVENTS, groupId = GROUP)
    void on(ConsumerRecord<String, String> record) {
        var reply = json.readValue(record.value(), InventoryReply.class);
        if (reply.type() == null || reply.orderId() == null) {
            throw new InvalidEventException("Trả lời của inventory thiếu type hoặc orderId: " + reply);
        }
        switch (reply.type()) {
            case "InventoryReserved" -> saga.stockReserved(reply.orderId());
            case "InventoryRejected" -> saga.stockRejected(reply.orderId(), reply.reason());
            case "InventoryReleased" -> saga.stockReleased(reply.orderId());
            default -> log.info("[{}] bỏ qua {} của đơn #{}", GROUP, reply.type(), reply.orderId());
        }
    }

    /** Hợp đồng JSON của trả lời (phía NHẬN, bản sao riêng của order). */
    record InventoryReply(UUID eventId, String type, Long orderId, String reason) {}
}
