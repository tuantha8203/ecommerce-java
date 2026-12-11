package io.github.tuantha8203.ecommerce.app.inventory.internal;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Tồn kho của một sản phẩm")
public record StockLevel(
        Long productId,
        @Schema(description = "Số có thể bán") int available,

        @Schema(description = "Số đang giữ cho đơn chưa hoàn tất")
        int reserved,

        @Schema(description = "Phiên bản (optimistic locking), tăng 1 sau mỗi lần ghi")
        Long version) {

    static StockLevel from(StockItem item) {
        return new StockLevel(item.productId(), item.available(), item.reserved(), item.version());
    }
}
