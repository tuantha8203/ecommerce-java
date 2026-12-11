package io.github.tuantha8203.ecommerce.app.shared.web;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Chỉ dùng cho tài liệu OpenAPI: hình dạng JSON của một lỗi Problem Details.
 */
@Schema(name = "Problem", description = "Lỗi theo chuẩn Problem Details (RFC 9457)")
public record ApiProblem(
        @Schema(description = "Loại lỗi. Vắng mặt nghĩa là about:blank", example = "about:blank")
        String type,

        @Schema(description = "Tóm tắt loại lỗi", example = "Không tìm thấy")
        String title,

        @Schema(description = "HTTP status", example = "404")
        int status,

        @Schema(description = "Mô tả lần lỗi này", example = "Không tìm thấy sản phẩm có id = 999")
        String detail,

        @Schema(description = "Đường dẫn request gây lỗi", example = "/api/v1/products/999")
        String instance) {}
