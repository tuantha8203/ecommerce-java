/**
 * Module Catalog trong monolith. P40: CHỈ còn là client của catalog-service (Strangler Fig).
 * API công khai giữ nguyên (ProductLookup, ProductSummary) nên cart, inventory, order không phải sửa gì;
 * cài đặt trong internal đổi từ đọc MongoDB sang gọi HTTP GET /api/v1/products/summaries.
 */
@ApplicationModule(
        displayName = "Catalog (client của catalog-service)",
        allowedDependencies = {})
package io.github.tuantha8203.ecommerce.app.catalog;

import org.springframework.modulith.ApplicationModule;
