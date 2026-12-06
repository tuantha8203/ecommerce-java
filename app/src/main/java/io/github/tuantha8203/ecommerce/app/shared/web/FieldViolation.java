package io.github.tuantha8203.ecommerce.app.shared.web;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Một trường không hợp lệ")
public record FieldViolation(@Schema(example = "price") String field,
                             @Schema(example = "phải lớn hơn 0") String message) {
}