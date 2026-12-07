package io.github.tuantha8203.ecommerce.app.catalog;

import java.util.Optional;

/**
 * API công khai của module catalog: module khác tra cứu sản phẩm qua đây, không chạm vào MongoDB.
 */
public interface ProductLookup {

    Optional<ProductSummary> findById(Long productId);
}