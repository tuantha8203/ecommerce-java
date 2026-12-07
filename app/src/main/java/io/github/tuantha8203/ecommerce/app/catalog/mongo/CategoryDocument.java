package io.github.tuantha8203.ecommerce.app.catalog.mongo;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Nguồn sự thật của danh mục. Bất biến: muốn đổi thì tạo bản mới rồi save (ghi đè cả document).
 */
@Document(collection = "categories")
public record CategoryDocument(@Id Long id, String slug, String name) {
}