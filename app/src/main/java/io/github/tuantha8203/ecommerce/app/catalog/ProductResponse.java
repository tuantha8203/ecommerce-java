package io.github.tuantha8203.ecommerce.app.catalog;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

@Schema(description = "Một sản phẩm")
public record ProductResponse(@Schema(description = "Id do server cấp", example = "1") Long id,
                              @Schema(example = "AO-THUN-001") String sku, @Schema(example = "Áo thun nam") String name,
                              @Schema(example = "Cotton 100%, form regular") String description,
                              @Schema(description = "Giá bán (VND)", example = "150000") BigDecimal price) {

    static ProductResponse from(Product product) {
        return new ProductResponse(product.id(), product.sku(), product.name(), product.description(), product.price());
    }
}