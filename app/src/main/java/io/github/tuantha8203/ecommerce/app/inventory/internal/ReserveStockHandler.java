package io.github.tuantha8203.ecommerce.app.inventory.internal;

import io.github.tuantha8203.ecommerce.app.inventory.InsufficientStockException;
import io.github.tuantha8203.ecommerce.app.inventory.Inventory;
import io.github.tuantha8203.ecommerce.app.messaging.Outbox;
import io.github.tuantha8203.ecommerce.app.messaging.ProcessedEvents;
import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * P47: participant của saga checkout. Giữ hàng ALL-OR-NOTHING cho một đơn, trả lời qua outbox (inventory.events).
 *
 * <p>tx1: markProcessed + reserve từng dòng + InventoryReserved. Thiếu hàng → tx1 rollback HẾT (cả các dòng đã giữ
 * lẫn markProcessed) → tx2: markProcessed + InventoryRejected.
 *
 * <p>Vì sao 2 transaction: InsufficientStockException đi qua proxy @Transactional của InventoryService.reserve → tx bị
 * đánh dấu rollback-only; bắt lỗi rồi commit tiếp sẽ ra UnexpectedRollbackException.
 */
@Service
class ReserveStockHandler {

    static final String GROUP = "inventory";
    static final String RESERVE_STOCK = "ReserveStock";
    static final String RESERVED = "InventoryReserved";
    static final String REJECTED = "InventoryRejected";

    private final Inventory inventory;
    private final ProcessedEvents processedEvents;
    private final Outbox outbox;
    private final Clock clock;
    private final TransactionTemplate transactions;

    ReserveStockHandler(
            Inventory inventory,
            ProcessedEvents processedEvents,
            Outbox outbox,
            Clock clock,
            PlatformTransactionManager transactionManager) {
        this.inventory = inventory;
        this.processedEvents = processedEvents;
        this.outbox = outbox;
        this.clock = clock;
        this.transactions = new TransactionTemplate(transactionManager);
    }

    /** @return loại trả lời đã ghi vào outbox; rỗng nếu lệnh trùng (đã xử lý trước đó). */
    Optional<String> handle(ReserveStock command) {
        try {
            return Optional.ofNullable(transactions.execute(status -> reserveAll(command)));
        } catch (InsufficientStockException e) {
            return Optional.ofNullable(transactions.execute(status -> reject(command, e.getMessage())));
        }
    }

    private String reserveAll(ReserveStock command) {
        if (!processedEvents.markProcessed(GROUP, command.commandId())) {
            return null;
        }
        // Khoá theo productId TĂNG DẦN (ADR-003), kể cả khi bên gửi không sắp xếp.
        command.lines().stream()
                .sorted(Comparator.comparing(ReserveStock.Line::productId))
                .forEach(line -> inventory.reserve(line.productId(), line.quantity()));
        reply(command.orderId(), RESERVED, null);
        return RESERVED;
    }

    private String reject(ReserveStock command, String reason) {
        if (!processedEvents.markProcessed(GROUP, command.commandId())) {
            return null;
        }
        reply(command.orderId(), REJECTED, reason);
        return REJECTED;
    }

    private void reply(Long orderId, String type, String reason) {
        var message = new InventoryReply(UUID.randomUUID(), type, orderId, reason, clock.instant());
        // Key = orderId: trả lời của một đơn luôn vào cùng partition.
        outbox.append(
                message.eventId(),
                "Order",
                String.valueOf(orderId),
                type,
                InventoryTopicsConfig.INVENTORY_EVENTS,
                message);
    }

    /** Hợp đồng JSON của lệnh (phía NHẬN, bản sao riêng của inventory). */
    record ReserveStock(UUID commandId, String type, Long orderId, List<Line> lines) {
        record Line(Long productId, int quantity) {}
    }

    /** Hợp đồng JSON của trả lời. reason chỉ có ở InventoryRejected. */
    record InventoryReply(UUID eventId, String type, Long orderId, String reason, Instant occurredAt) {}
}
