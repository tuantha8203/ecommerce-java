package io.github.tuantha8203.ecommerce.app.catalog;

import java.math.BigDecimal;

/**
 * Điều kiện lọc. Trường nào null thì không lọc theo trường đó.
 */
record ProductFilter(Long categoryId, BigDecimal minPrice, BigDecimal maxPrice, String brand) {
}