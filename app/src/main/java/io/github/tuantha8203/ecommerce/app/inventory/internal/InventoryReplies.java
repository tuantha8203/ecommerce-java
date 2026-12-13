package io.github.tuantha8203.ecommerce.app.inventory.internal;

import io.github.tuantha8203.ecommerce.app.messaging.Outbox;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** P47: trả lời của inventory cho orchestrator, ghi vào outbox (MANDATORY) → inventory.events, key = orderId. */
@Component
class InventoryReplies {

    static final String RESERVED = "InventoryReserved";
    static final String REJECTED = "InventoryRejected";
    static final String RELEASED = "InventoryReleased";

    private final Outbox outbox;
    private final Clock clock;

    InventoryReplies(Outbox outbox, Clock clock) {
        this.outbox = outbox;
        this.clock = clock;
    }

    void send(Long orderId, String type, String reason) {
        var reply = new Reply(UUID.randomUUID(), type, orderId, reason, clock.instant());
        outbox.append(
                reply.eventId(), "Order", String.valueOf(orderId), type, InventoryTopicsConfig.INVENTORY_EVENTS, reply);
    }

    /** Hợp đồng JSON của trả lời. reason chỉ có ở InventoryRejected. */
    record Reply(UUID eventId, String type, Long orderId, String reason, Instant occurredAt) {}
}
