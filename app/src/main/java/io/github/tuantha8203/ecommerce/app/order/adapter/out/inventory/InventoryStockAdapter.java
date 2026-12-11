package io.github.tuantha8203.ecommerce.app.order.adapter.out.inventory;

import io.github.tuantha8203.ecommerce.app.inventory.InsufficientStockException;
import io.github.tuantha8203.ecommerce.app.inventory.Inventory;
import io.github.tuantha8203.ecommerce.app.order.application.OutOfStockException;
import io.github.tuantha8203.ecommerce.app.order.application.port.out.StockReservation;
import org.springframework.stereotype.Component;

/**
 * Cài đặt port StockReservation bằng API của module inventory; dịch lỗi của inventory sang lỗi của order.
 */
@Component
class InventoryStockAdapter implements StockReservation {

    private final Inventory inventory;

    InventoryStockAdapter(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public void reserve(Long productId, int quantity) {
        try {
            inventory.reserve(productId, quantity);
        } catch (InsufficientStockException e) {
            throw new OutOfStockException(productId, quantity, e.available());
        }
    }

    @Override
    public void release(Long productId, int quantity) {
        inventory.release(productId, quantity);
    }

    @Override
    public void fulfill(Long productId, int quantity) {
        inventory.fulfill(productId, quantity);
    }
}
