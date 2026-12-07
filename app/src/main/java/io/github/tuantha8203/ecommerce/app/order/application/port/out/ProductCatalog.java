package io.github.tuantha8203.ecommerce.app.order.application.port.out;

import io.github.tuantha8203.ecommerce.app.order.domain.ProductSnapshot;

import java.util.Optional;

/**
 * Port ra: đơn hàng cần biết sku và giá hiện tại của sản phẩm. Không biết catalog nằm ở MongoDB hay service khác (P40).
 */
public interface ProductCatalog {

    Optional<ProductSnapshot> findById(Long productId);
}