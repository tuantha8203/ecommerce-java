package io.github.tuantha8203.ecommerce.app.catalog.internal;

import io.github.tuantha8203.ecommerce.app.catalog.ProductSummary;
import java.util.List;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

/**
 * P41: HTTP interface. Spring sinh proxy, mỗi lời gọi method là một request tới catalog-service.
 * Base URL và timeout KHÔNG nằm ở đây mà ở nhóm "catalog" (spring.http.serviceclient.catalog.*).
 */
@HttpExchange("/api/v1/products")
interface CatalogClient {

    /** GET /api/v1/products/summaries?ids=1&ids=2 — catalog-service nhận tối đa 100 id mỗi lần. */
    @GetExchange("/summaries")
    List<ProductSummary> summaries(@RequestParam("ids") List<Long> ids);
}
