package io.github.tuantha8203.ecommerce.app.catalog;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

@Schema(description = "Xin URL để upload một ảnh")
public record ImageUploadRequest(
        @Schema(example = "image/png", description = "image/jpeg, image/png hoặc image/webp") @NotBlank
        String contentType,

        @Schema(example = "245760", description = "Kích thước file, byte. URL chỉ nhận đúng số byte này")
        @NotNull
        @Positive
        Long sizeBytes) {}
