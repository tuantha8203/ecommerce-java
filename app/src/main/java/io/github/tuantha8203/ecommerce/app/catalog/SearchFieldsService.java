package io.github.tuantha8203.ecommerce.app.catalog;

import com.mongodb.bulk.BulkWriteResult;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Projections;
import com.mongodb.client.model.Sorts;
import com.mongodb.client.model.UpdateOneModel;
import com.mongodb.client.model.Updates;
import com.mongodb.client.model.WriteModel;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.SearchText;
import java.util.ArrayList;
import java.util.List;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Service;

/**
 * Tính lại search.name/search.description cho MỌI sản phẩm: dùng sau khi thêm tính năng (dữ liệu cũ chưa có)
 * hoặc khi đổi cách chuẩn hoá. Đọc theo keyset (P15), $set theo lô bằng bulkWrite.
 * Chỉ $set đúng 2 trường: không đụng rating, brand… (khác với save() ghi đè cả document).
 */
@Service
public class SearchFieldsService {

    private static final int BATCH_SIZE = 1_000;

    private final MongoTemplate mongo;

    public SearchFieldsService(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    /**
     * @return số document thực sự thay đổi (chạy lại lần hai trả về 0)
     */
    public long rebuildAll() {
        MongoCollection<Document> products = mongo.getCollection("products");
        long modified = 0;
        long lastId = 0;
        while (true) {
            List<Document> batch = products.find(Filters.gt("_id", lastId))
                    .projection(Projections.include("name", "description"))
                    .sort(Sorts.ascending("_id"))
                    .limit(BATCH_SIZE)
                    .into(new ArrayList<>());
            if (batch.isEmpty()) {
                return modified;
            }
            List<WriteModel<Document>> writes = new ArrayList<>(batch.size());
            for (Document product : batch) {
                writes.add(new UpdateOneModel<>(
                        Filters.eq("_id", product.get("_id")),
                        Updates.combine(
                                Updates.set("search.name", SearchText.normalize(product.getString("name"))),
                                Updates.set(
                                        "search.description",
                                        SearchText.normalize(product.getString("description"))))));
            }
            BulkWriteResult result = products.bulkWrite(writes);
            modified += result.getModifiedCount();
            lastId = ((Number) batch.getLast().get("_id")).longValue();
        }
    }
}
