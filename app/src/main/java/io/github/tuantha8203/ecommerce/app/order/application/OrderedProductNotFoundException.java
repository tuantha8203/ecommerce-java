package io.github.tuantha8203.ecommerce.app.order.application;

import io.github.tuantha8203.ecommerce.app.shared.error.ResourceNotFoundException;

/**
 * Thông điệp giữ nguyên như trước (P14): hợp đồng lỗi của API không đổi.
 */
public class OrderedProductNotFoundException extends ResourceNotFoundException {

    public OrderedProductNotFoundException(Long productId) {
        super("Không tìm thấy sản phẩm có id = " + productId);
    }
}
