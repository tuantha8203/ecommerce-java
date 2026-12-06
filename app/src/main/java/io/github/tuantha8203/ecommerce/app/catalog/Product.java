package io.github.tuantha8203.ecommerce.app.catalog;

import java.math.BigDecimal;

public record Product(Long id, String sku, String name, String description, BigDecimal price) {

    public Product withId(Long newId) {
        return new Product(newId, sku, name, description, price);
    }
}