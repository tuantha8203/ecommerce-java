package io.github.tuantha8203.ecommerce.app.catalog;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.Map;

@Schema(description = "Dữ liệu để tạo hoặc thay thế toàn bộ một sản phẩm")
public record ProductRequest(
        @Schema(
                description = "Mã SKU: chữ in hoa và số, ngăn cách bằng một dấu gạch ngang",
                example = "AO-THUN-001",
                pattern = "^[A-Z0-9]+(-[A-Z0-9]+)*$",
                minLength = 3,
                maxLength = 32)
        @NotBlank
        @Sku
        String sku,

        @Schema(description = "Tên hiển thị", example = "Áo thun nam") @NotBlank @Size(max = 200)
        String name,

        @Schema(description = "Mô tả chi tiết (không bắt buộc)", example = "Cotton 100%, form regular")
        @Size(max = 2000)
        String description,

        @Schema(description = "Giá bán, đơn vị VND, số nguyên", example = "150000")
        @NotNull
        @Positive
        @Digits(integer = 12, fraction = 0)
        BigDecimal price,

        @Schema(description = "Id danh mục", example = "1") @NotNull
        Long categoryId,

        @Schema(
                description = "Thuộc tính riêng theo loại hàng (không bắt buộc), tối đa 30 khoá",
                example = "{\"size\":\"M\",\"color\":\"Đen\"}")
        @Size(max = 30)
        Map<String, Object> attributes,

        @Schema(description = "Thương hiệu (không bắt buộc)", example = "Coolmate") @Size(max = 100)
        String brand) {
    /**
     * Giữ constructor cũ: code và test đang gọi 5 tham số không phải sửa.
     */
    public ProductRequest(String sku, String name, String description, BigDecimal price, Long categoryId) {
        this(sku, name, description, price, categoryId, null, null);
    }

    Map<String, Object> attributesOrEmpty() {
        return attributes == null ? Map.of() : attributes;
    }
}
