package io.github.tuantha8203.ecommerce.app.order.adapter.out.messaging;

import io.github.tuantha8203.ecommerce.app.messaging.Outbox;
import io.github.tuantha8203.ecommerce.app.order.application.port.out.CheckoutCommands;
import java.time.Clock;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * P47: lệnh của orchestrator đi qua outbox (Outbox.append là MANDATORY → cùng transaction với trạng thái saga).
 * Key = orderId: mọi lệnh của một đơn vào cùng partition → ReserveStock luôn được xử lý trước ReleaseStock.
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
        send(InventoryCommand.RESERVE_STOCK, orderId, quantitiesByProduct);
    }

    @Override
    public void releaseStock(Long orderId, Map<Long, Integer> quantitiesByProduct) {
        send(InventoryCommand.RELEASE_STOCK, orderId, quantitiesByProduct);
    }

    private void send(String type, Long orderId, Map<Long, Integer> quantitiesByProduct) {
        // Giữ nguyên thứ tự của map (TreeMap): inventory khoá hàng theo thứ tự productId (ADR-003).
        var lines = quantitiesByProduct.entrySet().stream()
                .map(e -> new InventoryCommand.Line(e.getKey(), e.getValue()))
                .toList();
        var command = new InventoryCommand(UUID.randomUUID(), type, orderId, lines, clock.instant());
        outbox.append(command.commandId(), "Order", String.valueOf(orderId), type, INVENTORY_COMMANDS, command);
    }
}
