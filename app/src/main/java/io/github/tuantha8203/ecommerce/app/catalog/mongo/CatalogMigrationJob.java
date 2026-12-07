package io.github.tuantha8203.ecommerce.app.catalog.mongo;

import static org.springframework.data.mongodb.core.query.Criteria.where;
import static org.springframework.data.mongodb.core.query.Query.query;

import com.mongodb.bulk.BulkWriteResult;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Profile;
import org.springframework.data.mongodb.core.BulkOperations;
import org.springframework.data.mongodb.core.BulkOperations.BulkMode;
import org.springframework.data.mongodb.core.FindAndReplaceOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Chép catalog từ PostgreSQL sang MongoDB MỘT LẦN, chỉ chạy với profile migrate-catalog.
 * - Đọc theo keyset (id > ? order by id limit 1000, P15): mỗi lô nhanh như nhau, không giữ transaction dài.
 * - Ghi bằng bulk replaceOne + upsert theo _id: chạy lại bao nhiêu lần cũng ra cùng kết quả (idempotent).
 * - Giữ nguyên id, rồi đẩy bộ đếm lên id lớn nhất để sản phẩm mới không trùng id.
 * - Cuối cùng đối chiếu số lượng hai bên; lệch thì dừng với lỗi.
 */
@Component
@Profile("migrate-catalog")
class CatalogMigrationJob implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(CatalogMigrationJob.class);
    private static final int BATCH_SIZE = 1_000;

    private final JdbcClient jdbc;
    private final MongoTemplate mongo;
    private final MongoSequenceGenerator sequences;
    private final ConfigurableApplicationContext context;

    CatalogMigrationJob(JdbcClient jdbc, MongoTemplate mongo, MongoSequenceGenerator sequences, ConfigurableApplicationContext context) {
        this.jdbc = jdbc;
        this.mongo = mongo;
        this.sequences = sequences;
        this.context = context;
    }

    @Override
    public void run(ApplicationArguments args) {
        long started = System.nanoTime();
        Map<Long, CategoryRef> categories = copyCategories();
        copyProducts(categories);
        verify();
        log.info("Hoàn tất sau {} ms", Duration.ofNanos(System.nanoTime() - started).toMillis());
        System.exit(SpringApplication.exit(context, () -> 0));
    }

    private Map<Long, CategoryRef> copyCategories() {
        List<CategoryDocument> rows = jdbc.sql("select id, slug, name from categories order by id").query((rs, rowNum) -> new CategoryDocument(rs.getLong("id"), rs.getString("slug"), rs.getString("name"))).list();
        BulkWriteResult result = upsertAll(rows, CategoryDocument::id, CategoryDocument.class);
        sequences.advanceTo("categories", rows.getLast().id());
        log.info("Danh mục: đọc {}, thêm mới {}, khớp {}, thay đổi {}", rows.size(), result.getUpserts().size(), result.getMatchedCount(), result.getModifiedCount());
        return rows.stream().collect(Collectors.toMap(CategoryDocument::id, CategoryRef::of));
    }

    private void copyProducts(Map<Long, CategoryRef> categories) {
        long lastId = 0;
        long read = 0, inserted = 0, matched = 0, modified = 0;
        int batches = 0;
        while (true) {
            List<ProductDocument> batch = jdbc.sql("""
                    select id, sku, name, description, price, category_id, created_at
                    from products where id > :lastId order by id limit :limit""").param("lastId", lastId).param("limit", BATCH_SIZE).query((rs, rowNum) -> new ProductDocument(rs.getLong("id"), rs.getString("sku"), rs.getString("name"), rs.getString("description"), rs.getBigDecimal("price"), categories.get(rs.getLong("category_id")), Map.of(), rs.getObject("created_at", OffsetDateTime.class).toInstant())).list();
            if (batch.isEmpty()) {
                break;
            }
            BulkWriteResult result = upsertAll(batch, ProductDocument::id, ProductDocument.class);
            read += batch.size();
            inserted += result.getUpserts().size();
            matched += result.getMatchedCount();
            modified += result.getModifiedCount();
            batches++;
            lastId = batch.getLast().id();
        }
        sequences.advanceTo("products", lastId);
        log.info("Sản phẩm: {} lô, đọc {}, thêm mới {}, khớp {}, thay đổi {}, bộ đếm ≥ {}", batches, read, inserted, matched, modified, lastId);
    }

    private <T> BulkWriteResult upsertAll(List<T> documents, Function<T, Long> id, Class<T> type) {
        BulkOperations bulk = mongo.bulkOps(BulkMode.UNORDERED, type);
        for (T document : documents) {
            bulk.replaceOne(query(where("id").is(id.apply(document))), document, FindAndReplaceOptions.options().upsert());
        }
        return bulk.execute();
    }

    private void verify() {
        long inPostgres = jdbc.sql("select count(*) from products").query(Long.class).single();
        long inMongo = mongo.count(new Query(), ProductDocument.class);
        log.info("Đối chiếu: PostgreSQL {} sản phẩm, MongoDB {} sản phẩm", inPostgres, inMongo);
        if (inPostgres != inMongo) {
            throw new IllegalStateException("Số sản phẩm lệch: PostgreSQL " + inPostgres + " ≠ MongoDB " + inMongo);
        }
    }
}