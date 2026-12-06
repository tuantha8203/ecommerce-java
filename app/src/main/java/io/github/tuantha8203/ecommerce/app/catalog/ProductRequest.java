package io.github.tuantha8203.ecommerce.app.catalog;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record ProductRequest(@NotBlank @Sku String sku, @NotBlank @Size(max = 200) String name,
                             @Size(max = 2000) String description,
                             @NotNull @Positive @Digits(integer = 12, fraction = 0) BigDecimal price) {
}