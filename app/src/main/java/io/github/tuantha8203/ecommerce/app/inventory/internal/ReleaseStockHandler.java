package io.github.tuantha8203.ecommerce.app.inventory.internal;

import io.github.tuantha8203.ecommerce.app.inventory.Inventory;
import io.github.tuantha8203.ecommerce.app.messaging.ProcessedEvents;
import java.util.Comparator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * P47: participant – compensation, nhả hàng đã giữ của một đơn. MỘT transaction: compensation không có "từ chối";
 * lỗi nào cũng là lỗi hạ tầng → retry → DLT.
 */
@Service
class ReleaseStockHandler {

    private final Inventory inventory;
    private final ProcessedEvents processedEvents;
    private final InventoryReplies replies;

    ReleaseStockHandler(Inventory inventory, ProcessedEvents processedEvents, InventoryReplies replies) {
        this.inventory = inventory;
        this.processedEvents = processedEvents;
        this.replies = replies;
    }

    /** @return false nếu lệnh trùng (đã nhả rồi, không nhả lần hai). */
    @Transactional
    public boolean handle(InventoryCommand command) {
        if (!processedEvents.markProcessed(InventoryCommand.GROUP, command.commandId())) {
            return false;
        }
        command.lines().stream()
                .sorted(Comparator.comparing(InventoryCommand.Line::productId))
                .forEach(line -> inventory.release(line.productId(), line.quantity()));
        replies.send(command.orderId(), InventoryReplies.RELEASED, null);
        return true;
    }
}
