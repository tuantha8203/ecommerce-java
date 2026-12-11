package io.github.tuantha8203.ecommerce.app.catalog.mongo;

import static org.springframework.data.mongodb.core.query.Criteria.where;
import static org.springframework.data.mongodb.core.query.Query.query;

import java.util.List;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

/**
 * Danh mục gốc, tương đương V2__seed_categories.sql của PostgreSQL: có ở mọi môi trường.
 * setOnInsert chỉ ghi khi document CHƯA tồn tại: chạy mỗi lần khởi động vẫn an toàn,
 * và không ghi đè tên danh mục đã được đổi.
 */
@Component
class CatalogReferenceData implements InitializingBean {

    static final List<CategoryDocument> DEFAULT_CATEGORIES = List.of(
            new CategoryDocument(1L, "ao", "Áo"),
            new CategoryDocument(2L, "quan", "Quần"),
            new CategoryDocument(3L, "phu-kien", "Phụ kiện"));

    private final MongoTemplate mongo;
    private final MongoSequenceGenerator sequences;

    CatalogReferenceData(MongoTemplate mongo, MongoSequenceGenerator sequences) {
        this.mongo = mongo;
        this.sequences = sequences;
    }

    @Override
    public void afterPropertiesSet() {
        for (CategoryDocument category : DEFAULT_CATEGORIES) {
            mongo.upsert(
                    query(where("id").is(category.id())),
                    new Update().setOnInsert("slug", category.slug()).setOnInsert("name", category.name()),
                    CategoryDocument.class);
        }
        sequences.advanceTo("categories", DEFAULT_CATEGORIES.size());
    }
}
