package io.github.tuantha8203.ecommerce.app.catalog;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Xác nhận ảnh đã upload xong")
public record ConfirmImageRequest(
        @Schema(description = "key nhận được ở bước xin URL") @NotBlank @Size(max = 300)
        String key) {}
