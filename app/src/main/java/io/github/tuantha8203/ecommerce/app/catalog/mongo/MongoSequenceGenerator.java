package io.github.tuantha8203.ecommerce.app.catalog.mongo;

import static org.springframework.data.mongodb.core.query.Criteria.where;
import static org.springframework.data.mongodb.core.query.Query.query;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

/**
 * Id kiểu số cho Mongo: mỗi chuỗi số là một document trong collection counters, ví dụ {_id: "products", value: 42}.
 * findAndModify + $inc là MỘT thao tác nguyên tử trên một document: hai request đồng thời không bao giờ nhận cùng một số.
 */
@Component
public class MongoSequenceGenerator {

    private final MongoTemplate mongo;

    public MongoSequenceGenerator(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    public long next(String sequenceName) {
        Counter counter = mongo.findAndModify(
                query(where("_id").is(sequenceName)),
                new Update().inc("value", 1),
                FindAndModifyOptions.options()
                        .returnNew(true)
                        .upsert(true), // chưa có thì tạo, trả về giá trị SAU khi tăng
                Counter.class);
        return counter.value();
    }

    /**
     * Đảm bảo bộ đếm ít nhất bằng value (dùng sau khi chép dữ liệu có sẵn id).
     * $max chỉ ghi khi value lớn hơn giá trị hiện có: không bao giờ làm bộ đếm lùi lại.
     */
    public void advanceTo(String sequenceName, long value) {
        mongo.upsert(query(where("_id").is(sequenceName)), new Update().max("value", value), Counter.class);
    }

    @Document(collection = "counters")
    public record Counter(@Id String id, long value) {}
}
