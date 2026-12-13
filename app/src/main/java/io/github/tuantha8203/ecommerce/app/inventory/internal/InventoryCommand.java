package io.github.tuantha8203.ecommerce.app.inventory.internal;

import java.util.List;
import java.util.UUID;

/**
 * P47: hợp đồng JSON của lệnh trên inventory.commands (phía NHẬN, bản sao riêng của inventory).
 * commandId là khoá idempotency (processed_events, group "inventory").
 */
record InventoryCommand(UUID commandId, String type, Long orderId, List<Line> lines) {

    static final String GROUP = "inventory";
    static final String RESERVE_STOCK = "ReserveStock";
    static final String RELEASE_STOCK = "ReleaseStock";

    record Line(Long productId, int quantity) {}
}
