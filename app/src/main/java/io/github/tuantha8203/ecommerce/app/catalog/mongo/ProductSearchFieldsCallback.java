package io.github.tuantha8203.ecommerce.app.catalog.mongo;

import org.springframework.data.mongodb.core.mapping.event.BeforeConvertCallback;
import org.springframework.stereotype.Component;

/**
 * Spring Data gọi callback này TRƯỚC khi đổi entity thành BSON, ở mọi lần insert/save qua repository hay MongoTemplate.
 * Nhờ vậy không chỗ ghi nào quên cập nhật trường tìm kiếm. Record bất biến nên trả về một bản mới.
 * (Không chạy với updateMulti/$set/$merge thô: những thao tác đó không đi qua entity.)
 */
@Component
class ProductSearchFieldsCallback implements BeforeConvertCallback<ProductDocument> {

    @Override
    public ProductDocument onBeforeConvert(ProductDocument product, String collection) {
        return product.withSearch(SearchFields.of(product.name(), product.description()));
    }
}
