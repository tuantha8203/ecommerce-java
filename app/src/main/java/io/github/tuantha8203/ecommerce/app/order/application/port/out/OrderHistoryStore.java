package io.github.tuantha8203.ecommerce.app.order.application.port.out;

import io.github.tuantha8203.ecommerce.app.order.application.OrderHistoryView;
import java.util.List;

/** Port ra (P49): kho read model lịch sử đơn (MongoDB). */
public interface OrderHistoryStore {

    /**
     * Ghi đè bản chụp của đơn (bỏ qua view.timeline) và thêm mốc event vào dòng thời gian – CHỈ khi eventId chưa có.
     * Idempotent: gọi lại với cùng event không đổi gì.
     */
    void upsert(OrderHistoryView view, OrderHistoryView.Event event);

    /** Đơn mới nhất trước. */
    List<OrderHistoryView> findByCustomer(String customerEmail, int limit);
}
