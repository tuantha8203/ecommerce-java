package io.github.tuantha8203.ecommerce.app.catalog;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "Một đoạn sản phẩm (phân trang keyset)")
public record ProductSlice(List<ProductResponse> items,
                           @Schema(description = "Truyền vào ?after= để lấy trang kế tiếp. null nghĩa là đã hết") Long nextCursor) {
}