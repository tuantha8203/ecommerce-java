package io.github.tuantha8203.ecommerce.app.order.adapter.out.history;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * P49: hình dạng read model trong MongoDB (collection order_history). _id = orderId.
 * Index {customerEmail: 1, _id: -1}: "lịch sử của tôi, mới nhất trước" đọc thẳng từ index.
 */
@Document(MongoOrderHistoryStore.COLLECTION)
@CompoundIndex(name = "customer_recent", def = "{'customerEmail': 1, '_id': -1}")
record OrderHistoryDocument(
        @Id Long orderId,
        String customerEmail,
        String status,
        BigDecimal subtotal,
        BigDecimal discount,
        BigDecimal total,
        String currency,
        String promoCode,
        List<LineDoc> lines,
        List<EventDoc> timeline,
        Instant updatedAt) {

    record LineDoc(Long productId, String sku, BigDecimal unitPrice, int quantity) {}

    /** eventId lưu dạng chuỗi: không phụ thuộc cách driver mã hoá UUID. */
    record EventDoc(String eventId, String type, Instant occurredAt, Instant projectedAt) {}
}
