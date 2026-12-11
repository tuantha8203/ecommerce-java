package io.github.tuantha8203.ecommerce.app.order.adapter.out.catalog;

import io.github.tuantha8203.ecommerce.app.catalog.ProductLookup;
import io.github.tuantha8203.ecommerce.app.order.application.port.out.ProductCatalog;
import io.github.tuantha8203.ecommerce.app.order.domain.Money;
import io.github.tuantha8203.ecommerce.app.order.domain.ProductSnapshot;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * Cài đặt port ProductCatalog (P21) bằng API công khai của module catalog (P23).
 * Hai lớp bảo vệ: port giữ cho domain/application không biết catalog; ProductLookup giữ cho adapter
 * không biết MongoDB. Khi catalog tách service (P40), chỉ class này đổi sang gọi HTTP.
 */
@Component
class CatalogProductAdapter implements ProductCatalog {

    private final ProductLookup productLookup;

    CatalogProductAdapter(ProductLookup productLookup) {
        this.productLookup = productLookup;
    }

    @Override
    public Optional<ProductSnapshot> findById(Long productId) {
        return productLookup
                .findById(productId)
                .map(product -> new ProductSnapshot(product.id(), product.sku(), Money.vnd(product.price())));
    }
}
