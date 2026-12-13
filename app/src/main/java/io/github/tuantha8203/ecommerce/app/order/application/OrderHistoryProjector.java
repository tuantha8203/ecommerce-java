package io.github.tuantha8203.ecommerce.app.order.application;

import io.github.tuantha8203.ecommerce.app.order.application.port.in.FindOrderHistoryUseCase;
import io.github.tuantha8203.ecommerce.app.order.application.port.in.ProjectOrderHistoryUseCase;
import io.github.tuantha8203.ecommerce.app.order.application.port.out.OrderHistoryStore;
import io.github.tuantha8203.ecommerce.app.order.application.port.out.OrderRepository;
import io.github.tuantha8203.ecommerce.app.order.domain.Order;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * P49 CQRS – phía đọc. Sự kiện chỉ BÁO TIN ("đơn X đổi trạng thái lúc T"); projector đọc lại đơn từ phía ghi
 * (PostgreSQL) và ghi đè bản chụp mới nhất vào read model. Hệ quả: sự kiện trùng hay đến sai thứ tự đều vô hại –
 * bản chụp luôn là trạng thái hiện tại; timeline thêm mốc theo eventId (không trùng).
 */
@Service
class OrderHistoryProjector implements ProjectOrderHistoryUseCase, FindOrderHistoryUseCase {

    static final int HISTORY_LIMIT = 50;

    private static final Logger log = LoggerFactory.getLogger(OrderHistoryProjector.class);

    private final OrderRepository orders;
    private final OrderHistoryStore store;
    private final Clock clock;

    OrderHistoryProjector(OrderRepository orders, OrderHistoryStore store, Clock clock) {
        this.orders = orders;
        this.store = store;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public void project(UUID eventId, String type, Long orderId, Instant occurredAt) {
        Order order = orders.findById(orderId).orElse(null);
        if (order == null) {
            log.warn("Bỏ qua {} của đơn {}: đơn không còn ở phía ghi", type, orderId);
            return;
        }
        store.upsert(snapshot(order), new OrderHistoryView.Event(eventId, type, occurredAt, clock.instant()));
    }

    @Override
    public List<OrderHistoryView> historyOf(String customerEmail) {
        return store.findByCustomer(customerEmail, HISTORY_LIMIT);
    }

    private OrderHistoryView snapshot(Order order) {
        List<OrderHistoryView.Line> lines = order.lines().stream()
                .map(line -> new OrderHistoryView.Line(
                        line.productId(), line.sku(), line.unitPrice().amount(), line.quantity()))
                .toList();
        return new OrderHistoryView(
                order.id(),
                order.customerEmail(),
                order.status().name(),
                order.subtotal().amount(),
                order.discount().amount(),
                order.total().amount(),
                order.currency().getCurrencyCode(),
                order.promoCode(),
                lines,
                List.of(),
                clock.instant());
    }
}
