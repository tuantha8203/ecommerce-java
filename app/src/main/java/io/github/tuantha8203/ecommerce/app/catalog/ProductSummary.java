package io.github.tuantha8203.ecommerce.app.catalog;

import java.math.BigDecimal;

/**
 * Thông tin sản phẩm mà module KHÁC được thấy. Tách khỏi ProductDocument (nội bộ):
 * catalog đổi cách lưu trong MongoDB mà không làm vỡ module khác.
 */
public record ProductSummary(Long id, String sku, String name, BigDecimal price) {}
