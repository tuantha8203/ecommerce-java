package io.github.tuantha8203.ecommerce.app.catalog;

import java.math.BigDecimal;

public record ProductRequest(String sku, String name, String description, BigDecimal price) {
}