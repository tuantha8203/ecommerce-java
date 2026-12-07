package io.github.tuantha8203.ecommerce.app.order.domain;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Một dòng hàng: ảnh chụp sku và giá lúc đặt (P14). Tự kiểm tra tính hợp lệ khi được tạo.
 */
public record OrderLine(Long productId, String sku, BigDecimal unitPrice, int quantity) {

    public OrderLine {
        Objects.requireNonNull(productId, "productId");
        Objects.requireNonNull(sku, "sku");
        Objects.requireNonNull(unitPrice, "unitPrice");
        if (unitPrice.signum() < 0) {
            throw new IllegalArgumentException("Đơn giá không được âm");
        }
        if (quantity <= 0) {
            throw new IllegalArgumentException("Số lượng phải lớn hơn 0");
        }
    }

    public static OrderLine of(ProductSnapshot product, int quantity) {
        return new OrderLine(product.id(), product.sku(), product.price(), quantity);
    }

    public BigDecimal lineTotal() {
        return unitPrice.multiply(BigDecimal.valueOf(quantity));
    }
}