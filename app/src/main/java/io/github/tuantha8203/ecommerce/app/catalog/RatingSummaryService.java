package io.github.tuantha8203.ecommerce.app.catalog;

import static org.springframework.data.mongodb.core.query.Criteria.where;
import static org.springframework.data.mongodb.core.query.Query.query;

import io.github.tuantha8203.ecommerce.app.catalog.mongo.ProductDocument;
import java.util.List;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Service;

/**
 * Pipeline GHI dữ liệu: đọc reviews → gom theo sản phẩm → $merge vào products.
 * Toàn bộ chạy BÊN TRONG MongoDB: không có đánh giá nào đi qua mạng về ứng dụng.
 */
@Service
public class RatingSummaryService {

    private static final List<Document> REBUILD_PIPELINE =
            List.of(Document.parse("""
                { $group: { _id: "$productId", count: { $sum: 1 }, sum: { $sum: "$rating" } } }\
                """), Document.parse("""
                { $project: { rating: { count: "$count", sum: "$sum",
                                        average: { $round: [ { $divide: [ "$sum", "$count" ] }, 2 ] } } } }\
                """), Document.parse("""
                                        { $merge: { into: "products", on: "_id", whenMatched: "merge", whenNotMatched: "discard" } }\
                                        """));

    private final MongoTemplate mongo;

    public RatingSummaryService(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    /**
     * @return số sản phẩm đang có điểm đánh giá
     */
    public long rebuildAll() {
        mongo.getCollection("reviews").aggregate(REBUILD_PIPELINE).toCollection(); // pipeline kết thúc bằng $merge
        return mongo.count(query(where("rating.count").gt(0)), ProductDocument.class);
    }
}
