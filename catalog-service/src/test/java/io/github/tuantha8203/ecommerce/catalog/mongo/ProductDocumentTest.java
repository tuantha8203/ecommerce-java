package io.github.tuantha8203.ecommerce.catalog.mongo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.data.mongodb.core.query.Criteria.where;
import static org.springframework.data.mongodb.core.query.Query.query;

import com.mongodb.client.result.UpdateResult;
import io.github.tuantha8203.ecommerce.catalog.IntegrationTest;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.bson.Document;
import org.bson.types.Decimal128;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Update;

/**
 * Mongo không rollback theo test: mỗi test dùng tiền tố SKU và danh mục riêng, tự xoá trong @AfterEach.
 */
@IntegrationTest
@DisplayName("Catalog trên MongoDB")
class ProductDocumentTest {

    @Autowired
    MongoTemplate mongo;

    @Autowired
    ProductDocumentRepository products;

    @Autowired
    CategoryDocumentRepository categories;

    @Autowired
    MongoSequenceGenerator sequences;

    String prefix;
    CategoryDocument category;

    @BeforeEach
    void createCategory() {
        prefix = "T" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        category = categories.save(new CategoryDocument(sequences.next("categories"), prefix.toLowerCase(), "Áo"));
    }

    @AfterEach
    void cleanUp() {
        mongo.remove(query(where("sku").regex("^" + prefix)), ProductDocument.class);
        categories.deleteById(category.id());
    }

    @Test
    @DisplayName("mỗi sản phẩm một bộ thuộc tính riêng, kiểu dữ liệu được giữ nguyên")
    void dynamicAttributesKeepTheirTypes() {
        product("-SHIRT", "150000", Map.of("size", "M", "color", "Đen"));
        ProductDocument phone = product("-PHONE", "8990000", Map.of("ramGb", 8, "storageGb", 256, "has5g", true));

        // Đọc document thô (BSON) để thấy đúng thứ đang nằm trong MongoDB
        Document raw = mongo.getCollection("products")
                .find(new Document("_id", phone.id()))
                .first();
        Document attributes = raw.get("attributes", Document.class);

        assertThat(raw.get("price")).isInstanceOf(Decimal128.class);
        assertThat(attributes.get("ramGb")).isEqualTo(8);
        assertThat(attributes.get("has5g")).isEqualTo(true);
        assertThat(raw.get("category", Document.class).getString("name")).isEqualTo("Áo");
        assertThat(products.findById(phone.id()))
                .get()
                .extracting(ProductDocument::attributes)
                .isEqualTo(phone.attributes());
    }

    @Test
    @DisplayName("tìm theo thuộc tính động: attributes.color = Đen")
    void queryByDynamicAttribute() {
        product("-BLACK", "150000", Map.of("size", "M", "color", "Đen"));
        product("-WHITE", "150000", Map.of("size", "L", "color", "Trắng"));
        product("-PHONE", "8990000", Map.of("ramGb", 8));

        List<ProductDocument> black = mongo.find(
                query(where("category.id")
                        .is(category.id())
                        .and("attributes.color")
                        .is("Đen")),
                ProductDocument.class);

        assertThat(black).extracting(ProductDocument::sku).containsExactly(prefix + "-BLACK");
    }

    @Test
    @DisplayName("lọc khoảng giá so sánh theo SỐ (Decimal128), không theo chuỗi")
    void priceRangeComparesNumerically() {
        product("-CHEAP", "9000", Map.of());
        product("-MID", "100000", Map.of());
        product("-EXPENSIVE", "2000000", Map.of());

        List<ProductDocument> inRange = mongo.find(
                query(where("category.id")
                        .is(category.id())
                        .and("price")
                        .gte(new BigDecimal("50000"))
                        .lte(new BigDecimal("1000000"))),
                ProductDocument.class);

        assertThat(inRange).extracting(ProductDocument::sku).containsExactly(prefix + "-MID");
    }

    @Test
    @DisplayName("SKU trùng bị unique index chặn → DuplicateKeyException")
    void duplicateSkuIsRejected() {
        product("-DUP", "150000", Map.of());
        ProductDocument duplicate = new ProductDocument(
                sequences.next("products"),
                prefix + "-DUP",
                "Khác",
                null,
                new BigDecimal("1000"),
                CategoryRef.of(category),
                Map.of(),
                Instant.now());

        assertThatThrownBy(() -> products.insert(duplicate)).isInstanceOf(DuplicateKeyException.class);
    }

    @Test
    @DisplayName("bộ đếm cấp id tăng dần, không trùng")
    void sequenceIsStrictlyIncreasing() {
        long first = sequences.next("test-" + prefix);
        long second = sequences.next("test-" + prefix);
        long third = sequences.next("test-" + prefix);

        assertThat(List.of(first, second, third)).containsExactly(1L, 2L, 3L);
        mongo.remove(query(where("_id").is("test-" + prefix)), MongoSequenceGenerator.Counter.class);
    }

    @Test
    @DisplayName("cái giá của embed: đổi tên danh mục phải cập nhật bản chụp trong MỌI sản phẩm")
    void renamingCategoryRequiresUpdateMany() {
        product("-A", "150000", Map.of());
        product("-B", "250000", Map.of());

        categories.save(new CategoryDocument(category.id(), category.slug(), "Áo thun"));
        UpdateResult result = mongo.updateMulti(
                query(where("category.id").is(category.id())),
                new Update().set("category.name", "Áo thun"),
                ProductDocument.class);

        assertThat(result.getModifiedCount()).isEqualTo(2);
        assertThat(mongo.find(query(where("category.id").is(category.id())), ProductDocument.class))
                .extracting(p -> p.category().name())
                .containsOnly("Áo thun");
    }

    private ProductDocument product(String skuSuffix, String price, Map<String, Object> attributes) {
        return products.insert(new ProductDocument(
                sequences.next("products"),
                prefix + skuSuffix,
                "San pham " + skuSuffix,
                null,
                new BigDecimal(price),
                CategoryRef.of(category),
                attributes,
                Instant.now()));
    }
}
