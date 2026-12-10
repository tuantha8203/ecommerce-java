package io.github.tuantha8203.ecommerce.app.catalog.mongo;

import java.time.Instant;

/**
 * Ảnh sản phẩm: CHỈ là con trỏ tới object trên S3. key để quản lý (xoá…), url để hiển thị.
 */
public record ProductImage(String key, String url, String contentType, long sizeBytes, Instant uploadedAt) {
}