package io.github.tuantha8203.ecommerce.app.cart;

import io.github.tuantha8203.ecommerce.app.shared.error.ResourceNotFoundException;

class CartItemNotFoundException extends ResourceNotFoundException {

    CartItemNotFoundException(Long productId) {
        super("Sản phẩm có id = " + productId + " không có trong giỏ");
    }
}
