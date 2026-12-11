package io.github.tuantha8203.ecommerce.app.inventory.internal;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Đặt số hàng có thể bán")
public record StockRequest(
        @Schema(example = "10") @NotNull @Min(0) @Max(1_000_000)
        Integer available) {}
