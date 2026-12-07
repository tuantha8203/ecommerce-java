package io.github.tuantha8203.ecommerce.app.catalog.mongo;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Một sản phẩm = một document. attributes khác nhau theo loại hàng, giữ nguyên kiểu dữ liệu.
 * rating do RatingSummaryService tính từ reviews; null khi chưa có đánh giá.
 * Mọi trường có trong MongoDB PHẢI có ở đây: save() ghi đè cả document, trường thiếu sẽ bị xoá.
 */
@Document(collection = "products")
public record ProductDocument(@Id Long id, String sku, String name, String description, BigDecimal price,
                              CategoryRef category, Map<String, Object> attributes, Instant createdAt, String brand,
                              RatingSummary rating) {

    /**
     * Constructor cũ (P18): code và test đang gọi 8 tham số không phải sửa. Spring Data dùng constructor đầy đủ của record.
     */
    public ProductDocument(Long id, String sku, String name, String description, BigDecimal price, CategoryRef category, Map<String, Object> attributes, Instant createdAt) {
        this(id, sku, name, description, price, category, attributes, createdAt, null, null);
    }
}