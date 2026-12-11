package io.github.tuantha8203.ecommerce.app.catalog;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "Kết quả tìm kiếm, liên quan nhất trước")
public record ProductSearchResult(
        @Schema(description = "Từ khoá sau khi chuẩn hoá (chữ thường, bỏ dấu)", example = "dien thoai")
        String query,

        List<Hit> items) {

    public record Hit(
            ProductResponse product,

            @Schema(description = "Điểm liên quan (textScore), càng cao càng liên quan")
            double score) {}
}
