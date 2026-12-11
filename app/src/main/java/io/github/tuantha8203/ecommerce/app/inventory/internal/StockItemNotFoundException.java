package io.github.tuantha8203.ecommerce.app.inventory.internal;

import io.github.tuantha8203.ecommerce.app.shared.error.ResourceNotFoundException;

class StockItemNotFoundException extends ResourceNotFoundException {

    StockItemNotFoundException(Long productId) {
        super("Sản phẩm id = " + productId + " chưa được khai báo tồn kho");
    }
}
