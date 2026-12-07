package io.github.tuantha8203.ecommerce.app.catalog.mongo;

import java.time.Instant;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Đánh giá là collection RIÊNG, tham chiếu sản phẩm qua productId (P18: không nhúng thứ không giới hạn).
 * Đây là nguồn sự thật; ProductDocument.rating chỉ là bản tóm tắt tính từ đây.
 */
@Document(collection = "reviews")
public record ReviewDocument(@Id Long id, Long productId, int rating, String comment, Instant createdAt) {
}