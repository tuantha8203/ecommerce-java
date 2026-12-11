package io.github.tuantha8203.ecommerce.app.catalog;

import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record ProductSearchQuery(
        @Parameter(
                description = "Từ khoá, có dấu hay không dấu đều được. Đặt trong \"…\" để tìm đúng cụm từ",
                example = "dien thoai")
        @NotBlank
        @Size(max = 100)
        String q,

        @Parameter(description = "Lọc theo danh mục") @Positive
        Long categoryId,

        @Parameter(description = "Số kết quả, 1–50", example = "20") @Min(1) @Max(50)
        Integer size) {

    int sizeOrDefault() {
        return size == null ? 20 : size;
    }
}
