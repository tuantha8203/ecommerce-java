package io.github.tuantha8203.ecommerce.app.order.application;

/**
 * P47: các bước của saga checkout (orchestration). Lưu trong bảng checkout_saga.
 * P47a: RESERVING_STOCK → STOCK_RESERVED (chờ khách thanh toán) | CANCELLED (inventory từ chối).
 * P47b sẽ thêm: PAYMENT_REQUESTED, RELEASING_STOCK, COMPLETED.
 */
public enum CheckoutSagaState {
    /** Đã gửi lệnh ReserveStock, chờ inventory trả lời. */
    RESERVING_STOCK,
    /** Inventory đã giữ đủ hàng. */
    STOCK_RESERVED,
    /** Saga kết thúc bằng huỷ đơn. */
    CANCELLED
}
