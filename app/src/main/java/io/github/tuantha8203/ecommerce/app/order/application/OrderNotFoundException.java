package io.github.tuantha8203.ecommerce.app.order.application;

import io.github.tuantha8203.ecommerce.app.shared.error.ResourceNotFoundException;

public class OrderNotFoundException extends ResourceNotFoundException {

    public OrderNotFoundException(Long id) {
        super("Không tìm thấy đơn hàng có id = " + id);
    }
}
