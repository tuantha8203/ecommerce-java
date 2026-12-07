package io.github.tuantha8203.ecommerce.app.order.domain;

import java.math.BigDecimal;

/**
 * Thông tin sản phẩm mà đơn hàng cần tại thời điểm đặt. Domain không biết sản phẩm đến từ MongoDB.
 */
public record ProductSnapshot(Long id, String sku, BigDecimal price) {
}