package io.github.tuantha8203.ecommerce.app.catalog;

import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * Tham số query của GET /products. Spring gắn từng query param vào thành phần cùng tên của record.
 */
public record ProductPageQuery(
        @Parameter(description = "Lọc theo danh mục") @Positive
        Long categoryId,

        @Parameter(description = "Giá tối thiểu (VND)") @PositiveOrZero
        BigDecimal minPrice,

        @Parameter(description = "Giá tối đa (VND)") @PositiveOrZero
        BigDecimal maxPrice,

        @Parameter(description = "Lọc theo thương hiệu", example = "Coolmate") @Size(max = 100)
        String brand,

        @Parameter(description = "Số trang, bắt đầu từ 0. Tối đa 10.000 để chặn offset quá sâu", example = "0")
        @PositiveOrZero
        @Max(10_000)
        Integer page,

        @Parameter(description = "Số sản phẩm mỗi trang, 1–100", example = "20") @Min(1) @Max(100)
        Integer size) {

    static final int DEFAULT_SIZE = 20;

    ProductFilter filter() {
        return new ProductFilter(categoryId, minPrice, maxPrice, brand);
    }

    int pageOrDefault() {
        return page == null ? 0 : page;
    }

    int sizeOrDefault() {
        return size == null ? DEFAULT_SIZE : size;
    }
}
