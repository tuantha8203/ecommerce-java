package io.github.tuantha8203.ecommerce.app.cart;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Đặt số lượng của một sản phẩm trong giỏ")
public record CartQuantityRequest(
        @Schema(example = "3") @NotNull @Min(1) @Max(99) Integer quantity) {}
