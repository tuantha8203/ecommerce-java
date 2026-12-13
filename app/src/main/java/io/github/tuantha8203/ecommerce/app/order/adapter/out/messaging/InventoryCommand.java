package io.github.tuantha8203.ecommerce.app.order.adapter.out.messaging;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * P47: hợp đồng JSON của lệnh gửi inventory trên topic inventory.commands (phía GỬI). Inventory giữ bản sao riêng.
 * Hai loại cùng hình dạng, phân biệt bằng type. commandId dùng làm khoá idempotency ở bên nhận.
 */
record InventoryCommand(UUID commandId, String type, Long orderId, List<Line> lines, Instant issuedAt) {

    static final String RESERVE_STOCK = "ReserveStock";
    /** Compensation: nhả số hàng đã giữ (thanh toán thất bại). */
    static final String RELEASE_STOCK = "ReleaseStock";

    record Line(Long productId, int quantity) {}
}
