package io.github.tuantha8203.ecommerce.catalog;

import io.github.tuantha8203.ecommerce.common.error.ResourceNotFoundException;

public class ProductNotFoundException extends ResourceNotFoundException {

    public ProductNotFoundException(Long id) {
        super("Không tìm thấy sản phẩm có id = " + id);
    }
}
