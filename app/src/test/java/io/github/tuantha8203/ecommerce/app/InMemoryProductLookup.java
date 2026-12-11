package io.github.tuantha8203.ecommerce.app;

import io.github.tuantha8203.ecommerce.app.catalog.ProductLookup;
import io.github.tuantha8203.ecommerce.app.catalog.ProductSummary;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * P40: "catalog-service giả" cho test của monolith. Thay HttpProductLookup bằng dữ liệu trong bộ nhớ:
 * test nhanh, không cần chạy catalog-service hay MongoDB. Bản thật được kiểm ở HttpProductLookupTest.
 * Thread-safe: OrderStockConcurrencyTest gọi từ nhiều luồng.
 */
public class InMemoryProductLookup implements ProductLookup {

    private final Map<Long, ProductSummary> products = new ConcurrentHashMap<>();

    /** Bắt đầu từ số lớn: id không trùng với id "không tồn tại" mà test hay dùng (999, 999999). */
    private final AtomicLong sequence = new AtomicLong(1_000_000);

    public Long add(String sku, String name, BigDecimal price) {
        Long id = sequence.incrementAndGet();
        products.put(id, new ProductSummary(id, sku, name, price));
        return id;
    }

    public void remove(Long id) {
        if (id != null) {
            products.remove(id);
        }
    }

    public void removeAll(Collection<Long> ids) {
        ids.forEach(this::remove);
    }

    @Override
    public Optional<ProductSummary> findById(Long productId) {
        return Optional.ofNullable(products.get(productId));
    }

    @Override
    public Map<Long, ProductSummary> findAllById(Collection<Long> productIds) {
        return productIds.stream()
                .distinct()
                .filter(products::containsKey)
                .collect(Collectors.toMap(Function.identity(), products::get));
    }
}
