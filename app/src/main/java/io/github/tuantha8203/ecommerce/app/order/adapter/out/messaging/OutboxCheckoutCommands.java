package io.github.tuantha8203.ecommerce.app.order.adapter.out.messaging;

import io.github.tuantha8203.ecommerce.app.messaging.Outbox;
import io.github.tuantha8203.ecommerce.app.order.application.port.out.CheckoutCommands;
import java.time.Clock;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * P47: lệnh của orchestrator đi qua outbox (Outbox.append là MANDATORY → cùng transaction với trạng thái saga).
 * Key = orderId: mọi lệnh của một đơn vào cùng partition, giữ thứ tự.
 */
@Component
class OutboxCheckoutCommands implements CheckoutCommands {

    static final String INVENTORY_COMMANDS = "inventory.commands";

    private final Outbox outbox;
    private final Clock clock;

    OutboxCheckoutCommands(Outbox outbox, Clock clock) {
        this.outbox = outbox;
        this.clock = clock;
    }

    @Override
    public void reserveStock(Long orderId, Map<Long, Integer> quantitiesByProduct) {
        // Giữ nguyên thứ tự của map (TreeMap từ quantitiesByProduct): inventory khoá hàng theo thứ tự productId
        // (ADR-003).
        var lines = quantitiesByProduct.entrySet().stream()
                .map(e -> new ReserveStockCommand.Line(e.getKey(), e.getValue()))
                .toList();
        var command =
                new ReserveStockCommand(UUID.randomUUID(), ReserveStockCommand.TYPE, orderId, lines, clock.instant());
        outbox.append(
                command.commandId(),
                "Order",
                String.valueOf(orderId),
                ReserveStockCommand.TYPE,
                INVENTORY_COMMANDS,
                command);
    }
}
