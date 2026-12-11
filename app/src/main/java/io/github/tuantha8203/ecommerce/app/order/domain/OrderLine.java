package io.github.tuantha8203.ecommerce.app.order.domain;

import java.util.Objects;

/**
 * Value object: một dòng hàng, ảnh chụp sku và đơn giá lúc đặt (P14).
 */
public record OrderLine(Long productId, String sku, Money unitPrice, int quantity) {

    public OrderLine {
        Objects.requireNonNull(productId, "productId");
        Objects.requireNonNull(sku, "sku");
        Objects.requireNonNull(unitPrice, "unitPrice");
        if (quantity <= 0) {
            throw new IllegalArgumentException("Số lượng phải lớn hơn 0");
        }
    }

    public static OrderLine of(ProductSnapshot product, int quantity) {
        return new OrderLine(product.id(), product.sku(), product.price(), quantity);
    }

    public Money lineTotal() {
        return unitPrice.times(quantity);
    }
}
