package io.github.tuantha8203.ecommerce.app.inventory.internal;

import io.github.tuantha8203.ecommerce.app.inventory.InsufficientStockException;
import io.github.tuantha8203.ecommerce.app.inventory.Inventory;
import io.github.tuantha8203.ecommerce.app.messaging.ProcessedEvents;
import java.util.Comparator;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * P47: participant – giữ hàng ALL-OR-NOTHING cho một đơn.
 *
 * <p>tx1: markProcessed + reserve từng dòng + InventoryReserved. Thiếu hàng → tx1 rollback HẾT (cả các dòng đã giữ
 * lẫn markProcessed) → tx2: markProcessed + InventoryRejected.
 *
 * <p>Vì sao 2 transaction: InsufficientStockException đi qua proxy @Transactional của InventoryService.reserve → tx bị
 * đánh dấu rollback-only; bắt lỗi rồi commit tiếp sẽ ra UnexpectedRollbackException.
 */
@Service
class ReserveStockHandler {

    private final Inventory inventory;
    private final ProcessedEvents processedEvents;
    private final InventoryReplies replies;
    private final TransactionTemplate transactions;

    ReserveStockHandler(
            Inventory inventory,
            ProcessedEvents processedEvents,
            InventoryReplies replies,
            PlatformTransactionManager transactionManager) {
        this.inventory = inventory;
        this.processedEvents = processedEvents;
        this.replies = replies;
        this.transactions = new TransactionTemplate(transactionManager);
    }

    /** @return loại trả lời đã ghi vào outbox; rỗng nếu lệnh trùng (đã xử lý trước đó). */
    Optional<String> handle(InventoryCommand command) {
        try {
            return Optional.ofNullable(transactions.execute(status -> reserveAll(command)));
        } catch (InsufficientStockException e) {
            return Optional.ofNullable(transactions.execute(status -> reject(command, e.getMessage())));
        }
    }

    private String reserveAll(InventoryCommand command) {
        if (!processedEvents.markProcessed(InventoryCommand.GROUP, command.commandId())) {
            return null;
        }
        // Khoá theo productId TĂNG DẦN (ADR-003), kể cả khi bên gửi không sắp xếp.
        command.lines().stream()
                .sorted(Comparator.comparing(InventoryCommand.Line::productId))
                .forEach(line -> inventory.reserve(line.productId(), line.quantity()));
        replies.send(command.orderId(), InventoryReplies.RESERVED, null);
        return InventoryReplies.RESERVED;
    }

    private String reject(InventoryCommand command, String reason) {
        if (!processedEvents.markProcessed(InventoryCommand.GROUP, command.commandId())) {
            return null;
        }
        replies.send(command.orderId(), InventoryReplies.REJECTED, reason);
        return InventoryReplies.REJECTED;
    }
}
