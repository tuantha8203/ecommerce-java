package io.github.tuantha8203.ecommerce.app.order.adapter.out.messaging;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * P47: hợp đồng JSON của lệnh ReserveStock trên topic inventory.commands (phía GỬI). Inventory giữ bản sao riêng.
 * commandId dùng làm khoá idempotency ở bên nhận.
 */
record ReserveStockCommand(UUID commandId, String type, Long orderId, List<Line> lines, Instant issuedAt) {

    static final String TYPE = "ReserveStock";

    record Line(Long productId, int quantity) {}
}
