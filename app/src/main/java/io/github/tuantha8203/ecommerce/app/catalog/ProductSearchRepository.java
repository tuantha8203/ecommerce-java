package io.github.tuantha8203.ecommerce.app.catalog;

import static org.springframework.data.mongodb.core.query.Criteria.where;
import static org.springframework.data.mongodb.core.query.Query.query;

import io.github.tuantha8203.ecommerce.app.catalog.mongo.ProductDocument;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

/**
 * Như P15, nhưng trên MongoDB: skip/limit thay cho OFFSET/LIMIT, {_id: {$gt: …}} thay cho WHERE id > ?.
 */
@Repository
class ProductSearchRepository {

    private static final Sort BY_ID = Sort.by("id"); // Spring Data dịch "id" thành "_id"

    private final MongoTemplate mongo;

    ProductSearchRepository(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    /**
     * skip vẫn phải đi qua (page * size) mục trong index rồi bỏ đi: cùng vấn đề với OFFSET (P15).
     */
    List<ProductDocument> findPage(ProductFilter filter, int page, int size) {
        Query query = query(criteria(filter, null))
                .with(BY_ID)
                .skip((long) page * size)
                .limit(size);
        return mongo.find(query, ProductDocument.class);
    }

    long count(ProductFilter filter) {
        return mongo.count(query(criteria(filter, null)), ProductDocument.class);
    }

    List<ProductDocument> findAfter(ProductFilter filter, Long afterId, int limit) {
        return mongo.find(query(criteria(filter, afterId)).with(BY_ID).limit(limit), ProductDocument.class);
    }

    static Criteria criteria(ProductFilter filter, Long afterId) {
        List<Criteria> conditions = new ArrayList<>();
        if (filter.categoryId() != null) {
            conditions.add(where("category.id").is(filter.categoryId())); // → "category._id" trong MongoDB
        }
        if (filter.minPrice() != null) {
            conditions.add(where("price").gte(filter.minPrice()));
        }
        if (filter.maxPrice() != null) {
            conditions.add(where("price").lte(filter.maxPrice()));
        }
        if (afterId != null) {
            conditions.add(where("id").gt(afterId));
        }
        if (filter.brand() != null) {
            conditions.add(where("brand").is(filter.brand()));
        }
        return conditions.isEmpty() ? new Criteria() : new Criteria().andOperator(conditions);
    }
}
