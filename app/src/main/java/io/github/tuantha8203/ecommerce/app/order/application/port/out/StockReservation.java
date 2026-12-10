package io.github.tuantha8203.ecommerce.app.order.application.port.out;

/**
 * Port ra: giữ hàng cho đơn, trong transaction của use case.
 * Không đủ hàng → OutOfStockException. Application không biết tồn kho nằm ở module nào.
 */
public interface StockReservation {

    void reserve(Long productId, int quantity);
}