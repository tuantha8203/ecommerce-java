package io.github.tuantha8203.ecommerce.app.cart;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Thêm sản phẩm vào giỏ (cộng dồn nếu đã có)")
public record CartItemRequest(@Schema(example = "12") @NotNull Long productId,
                              @Schema(example = "2") @NotNull @Min(1) @Max(99) Integer quantity) {
}