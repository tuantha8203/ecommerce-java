package io.github.tuantha8203.ecommerce.app.catalog;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;

/**
 * API công khai của module catalog: module khác tra cứu sản phẩm qua đây, không chạm vào MongoDB.
 */
public interface ProductLookup {

    Optional<ProductSummary> findById(Long productId);

    /**
     * Nhiều sản phẩm trong MỘT truy vấn (tránh N+1). Id không tồn tại thì không có mặt trong map.
     */
    Map<Long, ProductSummary> findAllById(Collection<Long> productIds);
}
