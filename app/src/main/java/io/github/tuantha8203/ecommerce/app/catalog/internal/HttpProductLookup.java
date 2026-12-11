package io.github.tuantha8203.ecommerce.app.catalog.internal;

import io.github.tuantha8203.ecommerce.app.catalog.ProductLookup;
import io.github.tuantha8203.ecommerce.app.catalog.ProductSummary;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * P40 Strangler Fig: thay MongoProductLookup (đọc thẳng database của catalog) bằng lời gọi HTTP tới catalog-service.
 * Monolith không còn quyền, cũng không còn cách nào đọc dữ liệu sản phẩm, ngoài API mà catalog-service công bố.
 * Lỗi mạng hoặc 5xx từ catalog-service được ném nguyên (→ 500 ở monolith). P41: timeout và lỗi rõ ràng hơn.
 */
@Component
class HttpProductLookup implements ProductLookup {

    /**
     * Giới hạn mỗi request của catalog-service (ProductSummaryController.MAX_IDS): nhiều hơn thì chia nhiều lần gọi.
     */
    static final int BATCH_SIZE = 100;

    private static final ParameterizedTypeReference<List<ProductSummary>> SUMMARIES =
            new ParameterizedTypeReference<>() {};

    private final RestClient catalog;

    HttpProductLookup(RestClient catalogRestClient) {
        this.catalog = catalogRestClient;
    }

    @Override
    public Optional<ProductSummary> findById(Long productId) {
        return Optional.ofNullable(findAllById(List.of(productId)).get(productId));
    }

    @Override
    public Map<Long, ProductSummary> findAllById(Collection<Long> productIds) {
        List<Long> ids = productIds.stream().distinct().toList();
        Map<Long, ProductSummary> found = new HashMap<>();
        for (int from = 0; from < ids.size(); from += BATCH_SIZE) {
            List<Long> batch = ids.subList(from, Math.min(from + BATCH_SIZE, ids.size()));
            List<ProductSummary> summaries = catalog.get()
                    .uri(uri -> uri.path("/api/v1/products/summaries")
                            .queryParam("ids", batch)
                            .build())
                    .retrieve()
                    .body(SUMMARIES);
            if (summaries != null) {
                summaries.forEach(product -> found.put(product.id(), product));
            }
        }
        return found;
    }
}
