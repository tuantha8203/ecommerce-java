package io.github.tuantha8203.ecommerce.app.order.adapter.out.catalog;

import io.github.tuantha8203.ecommerce.app.catalog.ProductService;
import io.github.tuantha8203.ecommerce.app.order.application.port.out.ProductCatalog;
import io.github.tuantha8203.ecommerce.app.order.domain.Money;
import io.github.tuantha8203.ecommerce.app.order.domain.ProductSnapshot;

import java.util.Optional;

import org.springframework.stereotype.Component;

/**
 * Cài đặt port ProductCatalog bằng cách gọi module catalog trong cùng process.
 * Catalog chỉ lưu số, không lưu tiền tệ: adapter là nơi quyết định "giá catalog là VND".
 */
@Component
class CatalogProductAdapter implements ProductCatalog {

    private final ProductService productService;

    CatalogProductAdapter(ProductService productService) {
        this.productService = productService;
    }

    @Override
    public Optional<ProductSnapshot> findById(Long productId) {
        return productService.findById(productId).map(product -> new ProductSnapshot(product.id(), product.sku(), Money.vnd(product.price())));
    }
}