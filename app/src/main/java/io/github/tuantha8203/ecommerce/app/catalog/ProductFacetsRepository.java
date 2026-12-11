package io.github.tuantha8203.ecommerce.app.catalog;

import io.github.tuantha8203.ecommerce.app.catalog.mongo.ProductDocument;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.AggregationOperation;
import org.springframework.data.mongodb.core.aggregation.TypedAggregation;
import org.springframework.stereotype.Repository;

/**
 * MỘT pipeline: $match (dùng index như mọi query) → $facet (chạy nhiều pipeline con trên CÙNG tập kết quả).
 * Stage $facet viết bằng JSON giống hệt mongosh để dễ đối chiếu; trong JSON thô phải dùng tên trường thật
 * trong MongoDB ("category._id", P18), không phải tên thuộc tính Java.
 */
@Repository
class ProductFacetsRepository {

    /**
     * Phải khớp boundaries trong $bucket bên dưới. Khoảng cuối (≥ 5.000.000) là bucket "default".
     */
    static final List<Long> PRICE_BOUNDARIES = List.of(0L, 100_000L, 500_000L, 1_000_000L, 5_000_000L);

    private static final String OPEN_ENDED_BUCKET = "5000000+";

    private static final AggregationOperation FACET_STAGE = context -> Document.parse("""
            { $facet: {
                total:       [ { $count: "value" } ],
                categories:  [ { $group: { _id: "$category._id", name: { $first: "$category.name" }, count: { $sum: 1 } } },
                               { $sort: { _id: 1 } } ],
                brands:      [ { $sortByCount: { $ifNull: [ "$brand", "(không rõ)" ] } } ],
                priceRanges: [ { $bucket: { groupBy: "$price",
                                            boundaries: [ 0, 100000, 500000, 1000000, 5000000 ],
                                            default: "5000000+",
                                            output: { count: { $sum: 1 } } } } ],
                rating:      [ { $match: { "rating.count": { $gt: 0 } } },
                               { $group: { _id: null, reviewCount: { $sum: "$rating.count" }, ratingSum: { $sum: "$rating.sum" } } } ]
            } }""");

    private final MongoTemplate mongo;

    ProductFacetsRepository(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    ProductFacets facets(ProductFilter filter) {
        TypedAggregation<ProductDocument> aggregation = Aggregation.newAggregation(
                ProductDocument.class,
                Aggregation.match(ProductSearchRepository.criteria(
                        filter, null)), // Criteria được map "category.id" → "category._id"
                FACET_STAGE);
        Document result = mongo.aggregate(aggregation, Document.class).getUniqueMappedResult();
        return new ProductFacets(
                total(result), categories(result), brands(result), priceRanges(result), rating(result));
    }

    private static long total(Document result) {
        return result.getList("total", Document.class).stream()
                .findFirst()
                .map(d -> number(d.get("value")))
                .orElse(0L);
    }

    private static List<ProductFacets.CategoryCount> categories(Document result) {
        return result.getList("categories", Document.class).stream()
                .map(d -> new ProductFacets.CategoryCount(
                        number(d.get("_id")), d.getString("name"), number(d.get("count"))))
                .toList();
    }

    private static List<ProductFacets.BrandCount> brands(Document result) {
        return result.getList("brands", Document.class).stream()
                .map(d -> new ProductFacets.BrandCount(d.getString("_id"), number(d.get("count"))))
                .toList();
    }

    /**
     * $bucket không trả khoảng rỗng; điền đủ các khoảng để client luôn nhận cùng một hình dạng.
     */
    private static List<ProductFacets.PriceRangeCount> priceRanges(Document result) {
        Map<Object, Long> counts = result.getList("priceRanges", Document.class).stream()
                .collect(Collectors.toMap(
                        d -> d.get("_id") instanceof Number n ? (Object) n.longValue() : d.get("_id"),
                        d -> number(d.get("count"))));
        List<ProductFacets.PriceRangeCount> ranges = new ArrayList<>();
        for (int i = 0; i < PRICE_BOUNDARIES.size(); i++) {
            long from = PRICE_BOUNDARIES.get(i);
            boolean openEnded = i == PRICE_BOUNDARIES.size() - 1;
            Long to = openEnded ? null : PRICE_BOUNDARIES.get(i + 1);
            long count = counts.getOrDefault(openEnded ? OPEN_ENDED_BUCKET : from, 0L);
            ranges.add(new ProductFacets.PriceRangeCount(from, to, count));
        }
        return ranges;
    }

    /**
     * Trung bình có trọng số = tổng điểm / tổng số đánh giá, KHÔNG phải trung bình của các trung bình.
     */
    private static ProductFacets.RatingFacet rating(Document result) {
        return result.getList("rating", Document.class).stream()
                .findFirst()
                .map(d -> {
                    long count = number(d.get("reviewCount"));
                    long sum = number(d.get("ratingSum"));
                    return new ProductFacets.RatingFacet(
                            count, BigDecimal.valueOf(sum).divide(BigDecimal.valueOf(count), 2, RoundingMode.HALF_UP));
                })
                .orElse(new ProductFacets.RatingFacet(0, null));
    }

    private static long number(Object value) {
        return ((Number) value).longValue();
    }
}
