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

    InventoryCommandsKafkaListener(JsonMapper json, ReserveStockHandler reserveStock) {
        this.json = json;
        this.reserveStock = reserveStock;
    }

    @KafkaListener(topics = InventoryTopicsConfig.INVENTORY_COMMANDS, groupId = ReserveStockHandler.GROUP)
    void on(ConsumerRecord<String, String> record) {
        var command = json.readValue(record.value(), ReserveStockHandler.ReserveStock.class);
        if (!ReserveStockHandler.RESERVE_STOCK.equals(command.type())) {
            log.warn("[{}] bỏ qua lệnh chưa hỗ trợ: {}", ReserveStockHandler.GROUP, command.type());
            return;
        }
        validate(command);
        reserveStock
                .handle(command)
                .ifPresentOrElse(
                        reply -> log.info(
                                "[{}] đơn #{}: {} (partition {}, offset {})",
                                ReserveStockHandler.GROUP,
                                command.orderId(),
                                reply,
                                record.partition(),
                                record.offset()),
                        () -> log.info(
                                "[{}] bỏ qua lệnh trùng {} của đơn #{}",
                                ReserveStockHandler.GROUP,
                                command.commandId(),
                                command.orderId()));
    }

    private static void validate(ReserveStockHandler.ReserveStock command) {
        if (command.commandId() == null
                || command.orderId() == null
                || command.lines() == null
                || command.lines().isEmpty()) {
            throw new InvalidEventException("ReserveStock thiếu commandId, orderId hoặc lines: " + command);
        }
        for (var line : command.lines()) {
            if (line.productId() == null || line.quantity() <= 0) {
                throw new InvalidEventException("ReserveStock có dòng không hợp lệ: " + command);
            }
        }
    }
}
