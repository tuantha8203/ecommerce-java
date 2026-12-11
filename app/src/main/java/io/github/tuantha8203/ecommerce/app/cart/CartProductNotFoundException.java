package io.github.tuantha8203.ecommerce.app.cart;

import io.github.tuantha8203.ecommerce.app.shared.error.ResourceNotFoundException;

class CartProductNotFoundException extends ResourceNotFoundException {

    CartProductNotFoundException(Long productId) {
        super("Không tìm thấy sản phẩm có id = " + productId);
    }
}
