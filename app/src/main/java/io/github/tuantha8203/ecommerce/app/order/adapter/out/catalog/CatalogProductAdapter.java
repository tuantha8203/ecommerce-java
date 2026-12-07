package io.github.tuantha8203.ecommerce.app.order.adapter.out.catalog;

import io.github.tuantha8203.ecommerce.app.catalog.ProductService;
import io.github.tuantha8203.ecommerce.app.order.application.port.out.ProductCatalog;
import io.github.tuantha8203.ecommerce.app.order.domain.ProductSnapshot;

import java.util.Optional;

import org.springframework.stereotype.Component;

/**
 * Cài đặt port ProductCatalog bằng cách gọi module catalog trong cùng process.
 * Khi catalog tách thành service riêng (P40), chỉ class này đổi sang gọi HTTP; domain và application giữ nguyên.
 */
@Component
class CatalogProductAdapter implements ProductCatalog {

    private final ProductService productService;

    CatalogProductAdapter(ProductService productService) {
        this.productService = productService;
    }

    @Override
    public Optional<ProductSnapshot> findById(Long productId) {
        return productService.findById(productId).map(product -> new ProductSnapshot(product.id(), product.sku(), product.price()));
    }
}