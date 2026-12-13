package io.github.tuantha8203.ecommerce.app.inventory.internal;

import io.github.tuantha8203.ecommerce.app.messaging.InvalidEventException;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * P47: group "inventory" đọc inventory.commands. Lệnh hỏng → InvalidEventException → DLT ngay (P45);
 * lỗi hạ tầng → retry 3 lần → DLT; lệnh trùng → bỏ qua (processed_events).
 */
@Component
class InventoryCommandsKafkaListener {

    private static final Logger log = LoggerFactory.getLogger(InventoryCommandsKafkaListener.class);

    private final JsonMapper json;
    private final ReserveStockHandler reserveStock;
    private final ReleaseStockHandler releaseStock;

    InventoryCommandsKafkaListener(
            JsonMapper json, ReserveStockHandler reserveStock, ReleaseStockHandler releaseStock) {
        this.json = json;
        this.reserveStock = reserveStock;
        this.releaseStock = releaseStock;
    }

    @KafkaListener(topics = InventoryTopicsConfig.INVENTORY_COMMANDS, groupId = InventoryCommand.GROUP)
    void on(ConsumerRecord<String, String> record) {
        var command = json.readValue(record.value(), InventoryCommand.class);
        validate(command);
        switch (command.type()) {
            case InventoryCommand.RESERVE_STOCK ->
                reserveStock
                        .handle(command)
                        .ifPresentOrElse(reply -> handled(record, command, reply), () -> duplicate(command));
            case InventoryCommand.RELEASE_STOCK -> {
                if (releaseStock.handle(command)) {
                    handled(record, command, InventoryReplies.RELEASED);
                } else {
                    duplicate(command);
                }
            }
            default -> log.warn("[{}] bỏ qua lệnh chưa hỗ trợ: {}", InventoryCommand.GROUP, command.type());
        }
    }

    private static void handled(ConsumerRecord<String, String> record, InventoryCommand command, String reply) {
        log.info(
                "[{}] đơn #{}: {} → {} (partition {}, offset {})",
                InventoryCommand.GROUP,
                command.orderId(),
                command.type(),
                reply,
                record.partition(),
                record.offset());
    }

    private static void duplicate(InventoryCommand command) {
        log.info(
                "[{}] bỏ qua {} trùng ({}) của đơn #{}",
                InventoryCommand.GROUP,
                command.type(),
                command.commandId(),
                command.orderId());
    }

    private static void validate(InventoryCommand command) {
        if (command.type() == null
                || command.commandId() == null
                || command.orderId() == null
                || command.lines() == null
                || command.lines().isEmpty()) {
            throw new InvalidEventException("Lệnh inventory thiếu type, commandId, orderId hoặc lines: " + command);
        }
        for (var line : command.lines()) {
            if (line.productId() == null || line.quantity() <= 0) {
                throw new InvalidEventException("Lệnh inventory có dòng không hợp lệ: " + command);
            }
        }
    }
}
