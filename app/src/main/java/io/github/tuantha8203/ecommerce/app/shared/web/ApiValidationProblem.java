package io.github.tuantha8203.ecommerce.app.shared.web;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * Chỉ dùng cho tài liệu OpenAPI: lỗi 400 kèm danh sách trường không hợp lệ.
 */
@Schema(name = "ValidationProblem", description = "Problem Details cho lỗi dữ liệu đầu vào")
public record ApiValidationProblem(@Schema(example = "about:blank") String type,
                                   @Schema(example = "Dữ liệu không hợp lệ") String title,
                                   @Schema(example = "400") int status,
                                   @Schema(example = "Dữ liệu gửi lên không hợp lệ.") String detail,
                                   @Schema(example = "/api/v1/products") String instance,
                                   @Schema(description = "Có khi lỗi validation; vắng mặt khi JSON hỏng") List<FieldViolation> errors) {
}