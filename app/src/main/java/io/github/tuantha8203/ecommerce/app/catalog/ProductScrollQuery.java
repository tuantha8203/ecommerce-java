package io.github.tuantha8203.ecommerce.app.catalog;

import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * Tham số query của GET /products/scroll.
 */
public record ProductScrollQuery(
        @Parameter(description = "Lọc theo danh mục") @Positive
        Long categoryId,

        @Parameter(description = "Giá tối thiểu (VND)") @PositiveOrZero
        BigDecimal minPrice,

        @Parameter(description = "Giá tối đa (VND)") @PositiveOrZero
        BigDecimal maxPrice,

        @Parameter(description = "Lọc theo thương hiệu", example = "Coolmate") @Size(max = 100)
        String brand,

        @Parameter(description = "nextCursor của trang trước. Bỏ trống để lấy trang đầu") @Positive
        Long after,

        @Parameter(description = "Số sản phẩm mỗi trang, 1–100", example = "20") @Min(1) @Max(100)
        Integer size) {

    ProductFilter filter() {
        return new ProductFilter(categoryId, minPrice, maxPrice, brand);
    }

    int sizeOrDefault() {
        return size == null ? ProductPageQuery.DEFAULT_SIZE : size;
    }
}
