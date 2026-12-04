package io.github.tuantha8203.ecommerce.app.cart;

public record CartItem(String sku, int quantity) {

    public CartItem {
        if (sku == null || sku.isBlank()) {
            throw new IllegalArgumentException("sku must not be blank");
        }
        if (quantity <= 0) {
            throw new IllegalArgumentException("quantity must be positive: " + quantity);
        }
    }
}