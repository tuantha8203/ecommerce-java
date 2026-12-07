package io.github.tuantha8203.ecommerce.app.catalog;

import io.github.tuantha8203.ecommerce.app.catalog.mongo.ProductDocument;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "Một trang sản phẩm (phân trang offset)")
public record ProductPage(List<ProductResponse> items, @Schema(example = "0") int page,
                          @Schema(example = "20") int size,
                          @Schema(description = "Tổng số sản phẩm khớp bộ lọc (tốn một câu COUNT)") long totalElements,
                          int totalPages) {

    static ProductPage of(List<ProductDocument> products, int page, int size, long totalElements) {
        int totalPages = (int) ((totalElements + size - 1) / size);
        return new ProductPage(products.stream().map(ProductResponse::from).toList(), page, size, totalElements, totalPages);
    }
}