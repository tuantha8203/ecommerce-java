package io.github.tuantha8203.ecommerce.app.catalog.mongo;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Một sản phẩm = một document.
 * - rating: do RatingSummaryService tính từ reviews (P19).
 * - search: bản chuẩn hoá của name/description, do ProductSearchFieldsCallback điền mỗi lần lưu (P20).
 * Mọi trường có trong MongoDB PHẢI có ở đây: save() ghi đè cả document, trường thiếu sẽ bị xoá.
 */
@Document(collection = "products")
public record ProductDocument(@Id Long id, String sku, String name, String description, BigDecimal price,
                              CategoryRef category, Map<String, Object> attributes, Instant createdAt, String brand,
                              RatingSummary rating, SearchFields search) {

    /**
     * Constructor của P18 (8 tham số). Spring Data luôn dùng constructor đầy đủ của record khi đọc.
     */
    public ProductDocument(Long id, String sku, String name, String description, BigDecimal price, CategoryRef category, Map<String, Object> attributes, Instant createdAt) {
        this(id, sku, name, description, price, category, attributes, createdAt, null, null, null);
    }

    /**
     * Constructor của P19 (10 tham số). search được callback điền khi lưu.
     */
    public ProductDocument(Long id, String sku, String name, String description, BigDecimal price, CategoryRef category, Map<String, Object> attributes, Instant createdAt, String brand, RatingSummary rating) {
        this(id, sku, name, description, price, category, attributes, createdAt, brand, rating, null);
    }

    ProductDocument withSearch(SearchFields search) {
        return new ProductDocument(id, sku, name, description, price, category, attributes, createdAt, brand, rating, search);
    }
}