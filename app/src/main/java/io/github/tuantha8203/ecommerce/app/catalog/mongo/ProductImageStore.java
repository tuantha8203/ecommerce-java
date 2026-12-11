package io.github.tuantha8203.ecommerce.app.catalog.mongo;

import com.mongodb.client.result.UpdateResult;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;

/**
 * Thêm ảnh bằng MỘT lệnh updateOne nguyên tử, KHÔNG đọc–sửa–save:
 * hai lần xác nhận ảnh cùng lúc không ghi đè nhau, và giới hạn số ảnh được kiểm tra ngay trong lệnh ghi.
 */
@Repository
public class ProductImageStore {

    private final MongoTemplate mongo;

    ProductImageStore(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    /**
     * Chỉ $push khi: chưa đủ maxImages ảnh (phần tử thứ maxImages chưa tồn tại) VÀ chưa có ảnh cùng key.
     *
     * @return false nếu không thêm (đã đủ ảnh, hoặc key đã có, hoặc không có sản phẩm)
     */
    public boolean add(Long productId, ProductImage image, int maxImages) {
        Query query = Query.query(Criteria.where("_id")
                .is(productId)
                .and("images." + (maxImages - 1))
                .exists(false)
                .and("images.key")
                .ne(image.key()));
        UpdateResult result = mongo.updateFirst(query, new Update().push("images", image), ProductDocument.class);
        return result.getModifiedCount() == 1;
    }
}
