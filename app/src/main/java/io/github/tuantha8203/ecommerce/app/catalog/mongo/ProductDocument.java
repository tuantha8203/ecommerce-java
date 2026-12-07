package io.github.tuantha8203.ecommerce.app.catalog.mongo;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Một sản phẩm = một document. attributes khác nhau theo loại hàng, giữ nguyên kiểu dữ liệu:
 * áo:         {"size": "M", "color": "Đen"}
 * điện thoại: {"ramGb": 8, "storageGb": 256, "has5g": true}
 */
@Document(collection = "products")
public record ProductDocument(@Id Long id, String sku, String name, String description, BigDecimal price,
                              CategoryRef category, Map<String, Object> attributes, Instant createdAt) {
}