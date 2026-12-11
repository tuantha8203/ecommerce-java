package io.github.tuantha8203.ecommerce.app.catalog;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.util.List;

@Schema(description = "Đếm theo nhóm trên tập sản phẩm khớp bộ lọc")
public record ProductFacets(
        long total,
        List<CategoryCount> categories,
        @Schema(description = "Nhiều nhất trước") List<BrandCount> brands,

        @Schema(description = "Luôn đủ các khoảng, kể cả khoảng có 0 sản phẩm")
        List<PriceRangeCount> priceRanges,

        RatingFacet rating) {

    public record CategoryCount(Long id, String name, long count) {}

    public record BrandCount(String brand, long count) {}

    public record PriceRangeCount(
            long from,

            @Schema(description = "null: không giới hạn trên")
            Long to,

            long count) {}

    public record RatingFacet(
            long reviewCount,

            @Schema(description = "Trung bình có trọng số theo số đánh giá; null nếu chưa có đánh giá")
            BigDecimal average) {}
}
