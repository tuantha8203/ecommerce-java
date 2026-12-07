package io.github.tuantha8203.ecommerce.app.catalog;

import io.github.tuantha8203.ecommerce.app.catalog.mongo.ProductDocument;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.util.Map;

@Schema(description = "Một sản phẩm")
public record ProductResponse(@Schema(description = "Id do server cấp", example = "1") Long id,
                              @Schema(example = "AO-THUN-001") String sku, @Schema(example = "Áo thun nam") String name,
                              @Schema(example = "Cotton 100%, form regular") String description,
                              @Schema(description = "Giá bán (VND)", example = "150000") BigDecimal price,
                              @Schema(description = "Id danh mục", example = "1") Long categoryId,
                              @Schema(description = "Thuộc tính riêng theo loại hàng", example = "{\"size\":\"M\",\"color\":\"Đen\"}") Map<String, Object> attributes) {

    static ProductResponse from(ProductDocument product) {
        return new ProductResponse(product.id(), product.sku(), product.name(), product.description(), product.price(), product.category().id(), product.attributes());
    }
}