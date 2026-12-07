package io.github.tuantha8203.ecommerce.app.catalog.mongo;

import io.github.tuantha8203.ecommerce.app.catalog.ProductLookup;
import io.github.tuantha8203.ecommerce.app.catalog.ProductSummary;

import java.util.Optional;

import org.springframework.stereotype.Component;

/**
 * Cài đặt API công khai bằng MongoDB. Package-private: module khác chỉ biết interface ProductLookup.
 */
@Component
class MongoProductLookup implements ProductLookup {

    private final ProductDocumentRepository products;

    MongoProductLookup(ProductDocumentRepository products) {
        this.products = products;
    }

    @Override
    public Optional<ProductSummary> findById(Long productId) {
        return products.findById(productId).map(product -> new ProductSummary(product.id(), product.sku(), product.name(), product.price()));
    }
}