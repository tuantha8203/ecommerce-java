package io.github.tuantha8203.ecommerce.app.catalog.mongo;

import io.github.tuantha8203.ecommerce.app.catalog.ProductLookup;
import io.github.tuantha8203.ecommerce.app.catalog.ProductSummary;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;
import org.springframework.stereotype.Component;

/**
 * Cài đặt API công khai bằng MongoDB. Package-private: module khác chỉ biết interface ProductLookup.
 * KHÔNG đi qua cache (P24): order và cart cần giá mới nhất.
 */
@Component
class MongoProductLookup implements ProductLookup {

    private final ProductDocumentRepository products;

    MongoProductLookup(ProductDocumentRepository products) {
        this.products = products;
    }

    @Override
    public Optional<ProductSummary> findById(Long productId) {
        return products.findById(productId).map(MongoProductLookup::toSummary);
    }

    @Override
    public Map<Long, ProductSummary> findAllById(Collection<Long> productIds) {
        return StreamSupport.stream(products.findAllById(productIds).spliterator(), false)
                .map(MongoProductLookup::toSummary)
                .collect(Collectors.toMap(ProductSummary::id, Function.identity()));
    }

    private static ProductSummary toSummary(ProductDocument product) {
        return new ProductSummary(product.id(), product.sku(), product.name(), product.price());
    }
}
