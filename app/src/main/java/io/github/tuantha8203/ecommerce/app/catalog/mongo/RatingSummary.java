package io.github.tuantha8203.ecommerce.app.catalog.mongo;

/**
 * Bản tóm tắt điểm đánh giá, tính sẵn từ collection reviews (computed pattern).
 * Lưu cả sum để cộng dồn trung bình CÓ TRỌNG SỐ qua nhiều sản phẩm (facets).
 */
public record RatingSummary(long count, long sum, double average) {
}