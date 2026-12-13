package io.github.tuantha8203.ecommerce.app.order.adapter.out.history;

import io.github.tuantha8203.ecommerce.app.order.application.OrderHistoryView;
import io.github.tuantha8203.ecommerce.app.order.application.port.out.OrderHistoryStore;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

/**
 * P49: read model lịch sử đơn trong MongoDB. Hai lệnh, mỗi lệnh tự idempotent:
 * (1) upsert bản chụp theo _id; (2) $push mốc vào timeline CHỈ KHI eventId chưa có (điều kiện trong query → nguyên tử).
 */
@Component
class MongoOrderHistoryStore implements OrderHistoryStore {

    static final String COLLECTION = "order_history";

    private final MongoTemplate mongo;

    MongoOrderHistoryStore(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    @Override
    public void upsert(OrderHistoryView view, OrderHistoryView.Event event) {
        List<OrderHistoryDocument.LineDoc> lines = view.lines().stream()
                .map(l -> new OrderHistoryDocument.LineDoc(l.productId(), l.sku(), l.unitPrice(), l.quantity()))
                .toList();
        Update snapshot = new Update()
                .set("customerEmail", view.customerEmail())
                .set("status", view.status())
                .set("subtotal", view.subtotal())
                .set("discount", view.discount())
                .set("total", view.total())
                .set("currency", view.currency())
                .set("promoCode", view.promoCode())
                .set("lines", lines)
                .set("updatedAt", view.updatedAt());
        mongo.upsert(byId(view.orderId()), snapshot, OrderHistoryDocument.class);

        var entry = new OrderHistoryDocument.EventDoc(
                event.eventId().toString(), event.type(), event.occurredAt(), event.projectedAt());
        Query withoutThisEvent = new Query(
                Criteria.where("_id").is(view.orderId()).and("timeline.eventId").ne(entry.eventId()));
        mongo.updateFirst(withoutThisEvent, new Update().push("timeline", entry), OrderHistoryDocument.class);
    }

    @Override
    public List<OrderHistoryView> findByCustomer(String customerEmail, int limit) {
        Query query = new Query(Criteria.where("customerEmail").is(customerEmail))
                .with(Sort.by(Sort.Direction.DESC, "_id"))
                .limit(limit);
        return mongo.find(query, OrderHistoryDocument.class).stream()
                .map(MongoOrderHistoryStore::toView)
                .toList();
    }

    private static Query byId(Long orderId) {
        return new Query(Criteria.where("_id").is(orderId));
    }

    private static OrderHistoryView toView(OrderHistoryDocument doc) {
        List<OrderHistoryView.Line> lines = doc.lines() == null
                ? List.of()
                : doc.lines().stream()
                        .map(l -> new OrderHistoryView.Line(l.productId(), l.sku(), l.unitPrice(), l.quantity()))
                        .toList();
        List<OrderHistoryView.Event> timeline = doc.timeline() == null
                ? List.of()
                : doc.timeline().stream()
                        .map(e -> new OrderHistoryView.Event(
                                UUID.fromString(e.eventId()), e.type(), e.occurredAt(), e.projectedAt()))
                        .toList();
        return new OrderHistoryView(
                doc.orderId(),
                doc.customerEmail(),
                doc.status(),
                doc.subtotal(),
                doc.discount(),
                doc.total(),
                doc.currency(),
                doc.promoCode(),
                lines,
                timeline,
                doc.updatedAt());
    }
}
