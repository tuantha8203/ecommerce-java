package io.github.tuantha8203.ecommerce.app.catalog;

import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record ProductFacetsQuery(@Parameter(description = "Lọc theo danh mục") @Positive Long categoryId,
                                 @Parameter(description = "Giá tối thiểu (VND)") @PositiveOrZero BigDecimal minPrice,
                                 @Parameter(description = "Giá tối đa (VND)") @PositiveOrZero BigDecimal maxPrice,
                                 @Parameter(description = "Lọc theo thương hiệu") @Size(max = 100) String brand) {

    ProductFilter filter() {
        return new ProductFilter(categoryId, minPrice, maxPrice, brand);
    }
}