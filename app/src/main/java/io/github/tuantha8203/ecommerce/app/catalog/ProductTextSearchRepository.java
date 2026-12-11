package io.github.tuantha8203.ecommerce.app.catalog;

import io.github.tuantha8203.ecommerce.app.catalog.mongo.ProductDocument;
import java.util.ArrayList;
import java.util.List;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Repository;

/**
 * $match { $text } → $addFields { score: textScore } → $sort score giảm dần → $limit.
 * $text phải nằm trong $match ĐẦU TIÊN, và mỗi pipeline chỉ có một $text.
 */
@Repository
class ProductTextSearchRepository {

    private final MongoTemplate mongo;

    ProductTextSearchRepository(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    List<ProductSearchResult.Hit> search(String normalizedQuery, Long categoryId, int size) {
        Document match = new Document("$text", new Document("$search", normalizedQuery));
        if (categoryId != null) {
            match.append("category._id", categoryId); // tên trường thật trong MongoDB (P18)
        }
        List<Document> pipeline = List.of(
                new Document("$match", match),
                new Document("$addFields", new Document("score", new Document("$meta", "textScore"))),
                new Document("$sort", new Document("score", -1).append("_id", 1)), // _id phá thế hoà: thứ tự ổn định
                new Document("$limit", size));

        List<ProductSearchResult.Hit> hits = new ArrayList<>();
        for (Document document : mongo.getCollection("products").aggregate(pipeline)) {
            ProductDocument product = mongo.getConverter().read(ProductDocument.class, document); // bỏ qua trường score
            hits.add(new ProductSearchResult.Hit(ProductResponse.from(product), document.getDouble("score")));
        }
        return hits;
    }
}
