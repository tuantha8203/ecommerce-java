package io.github.tuantha8203.ecommerce.app.order.application;

/**
 * P47: các bước của saga checkout (orchestration). Lưu trong bảng checkout_saga.
 *
 * <pre>
 * RESERVING_STOCK ─InventoryReserved→ STOCK_RESERVED ─thanh toán OK→ COMPLETED
 *       │                                   │
 * InventoryRejected                   thẻ bị từ chối → RELEASING_STOCK ─InventoryReleased→ CANCELLED
 *       └──────────────→ CANCELLED          huỷ đơn (nhả hàng đồng bộ) → CANCELLED
 * </pre>
 */
public enum CheckoutSagaState {
    /** Đã gửi ReserveStock, chờ inventory trả lời. */
    RESERVING_STOCK,
    /** Inventory đã giữ đủ hàng, chờ thanh toán. */
    STOCK_RESERVED,
    /** Đã thanh toán: saga kết thúc thành công. */
    COMPLETED,
    /** Compensation: đã gửi ReleaseStock, chờ inventory nhả hàng. */
    RELEASING_STOCK,
    /** Saga kết thúc bằng huỷ đơn. */
    CANCELLED;

    /** Đang chờ một bên tham gia trả lời: mọi thao tác khác trên đơn phải đợi (409). */
    public boolean inFlight() {
        return this == RESERVING_STOCK || this == RELEASING_STOCK;
    }
}
