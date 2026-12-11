package io.github.tuantha8203.ecommerce.app.catalog;

import java.math.BigDecimal;

/**
 * Thông tin sản phẩm mà module KHÁC được thấy. P40: cũng là hình dạng JSON của
 * GET /api/v1/products/summaries ở catalog-service, tức là HỢP ĐỒNG giữa hai service (P50: contract test).
 */
public record ProductSummary(Long id, String sku, String name, BigDecimal price) {}
