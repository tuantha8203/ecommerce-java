package io.github.tuantha8203.ecommerce.app.inventory.internal;

import io.github.tuantha8203.ecommerce.app.shared.error.ResourceNotFoundException;

class UnknownProductException extends ResourceNotFoundException {

    UnknownProductException(Long productId) {
        super("Không tìm thấy sản phẩm có id = " + productId);
    }
}
