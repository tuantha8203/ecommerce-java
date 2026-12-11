package io.github.tuantha8203.ecommerce.app.catalog.mongo;

import org.springframework.beans.factory.InitializingBean;
import org.springframework.data.domain.Sort.Direction;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.index.TextIndexDefinition.TextIndexDefinitionBuilder;
import org.springframework.stereotype.Component;

/**
 * Mongo không có migration schema như Flyway, nhưng index vẫn phải được quản lý tường minh.
 * createIndex là idempotent: index đã có với cùng định nghĩa thì không làm gì.
 * (Không bật spring.data.mongodb.auto-index-creation: index sinh ngầm từ annotation khó kiểm soát ở production.)
 */
@Component
class CatalogMongoIndexes implements InitializingBean {

    private final MongoTemplate mongo;

    CatalogMongoIndexes(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    @Override
    public void afterPropertiesSet() {
        mongo.indexOps(ProductDocument.class)
                .createIndex(new Index().on("sku", Direction.ASC).unique().named("uk_products_sku"));
        // Giống P17: so sánh bằng (category.id) trước, khoảng (price) sau
        mongo.indexOps(ProductDocument.class)
                .createIndex(new Index()
                        .on("category.id", Direction.ASC)
                        .on("price", Direction.ASC)
                        .named("ix_products_category_id_price"));
        mongo.indexOps(CategoryDocument.class)
                .createIndex(new Index().on("slug", Direction.ASC).unique().named("uk_categories_slug"));

        // Tính lại điểm theo từng sản phẩm, và sau này lấy đánh giá của một sản phẩm
        mongo.indexOps(ReviewDocument.class)
                .createIndex(new Index().on("productId", Direction.ASC).named("ix_reviews_product_id"));
        // Mỗi collection chỉ có MỘT text index. Trọng số: khớp ở tên ×10, ở mô tả ×2.
        // default_language "none": không stemming, không bỏ stop word (bộ của MongoDB không có tiếng Việt).
        // Đổi định nghĩa index sau này phải drop rồi tạo lại (tạo trùng tên khác tuỳ chọn sẽ lỗi).
        mongo.indexOps(ProductDocument.class)
                .createIndex(new TextIndexDefinitionBuilder()
                        .onField("search.name", 10F)
                        .onField("search.description", 2F)
                        .withDefaultLanguage("none")
                        .named("tx_products_search")
                        .build());
    }
}
