package io.github.tuantha8203.ecommerce.app.catalog;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;

/**
 * API công khai của module catalog: module khác tra cứu sản phẩm qua đây.
 * P40: dữ liệu sản phẩm nằm ở catalog-service. Cài đặt (HttpProductLookup) gọi HTTP; module khác không biết điều đó.
 */
public interface ProductLookup {

    Optional<ProductSummary> findById(Long productId);

    /**
     * Nhiều sản phẩm trong MỘT lần gọi (tránh N+1 qua mạng). Id không tồn tại thì không có mặt trong map.
     */
    Map<Long, ProductSummary> findAllById(Collection<Long> productIds);
}
