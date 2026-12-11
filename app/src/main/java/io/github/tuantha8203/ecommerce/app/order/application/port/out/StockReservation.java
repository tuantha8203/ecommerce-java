package io.github.tuantha8203.ecommerce.app.order.application.port.out;

/**
 * Port ra: tồn kho cho đơn hàng, trong transaction của use case.
 * Application không biết tồn kho nằm ở module nào.
 */
public interface StockReservation {

    /**
     * Giữ hàng khi đặt. Không đủ hàng → OutOfStockException.
     */
    void reserve(Long productId, int quantity);

    /**
     * Nhả hàng khi huỷ đơn.
     */
    void release(Long productId, int quantity);

    /**
     * Xuất kho khi giao đơn.
     */
    void fulfill(Long productId, int quantity);
}
