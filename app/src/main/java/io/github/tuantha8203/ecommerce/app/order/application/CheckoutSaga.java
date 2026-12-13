package io.github.tuantha8203.ecommerce.app.order.application;

import static io.github.tuantha8203.ecommerce.app.order.application.CheckoutSagaState.CANCELLED;
import static io.github.tuantha8203.ecommerce.app.order.application.CheckoutSagaState.RELEASING_STOCK;
import static io.github.tuantha8203.ecommerce.app.order.application.CheckoutSagaState.RESERVING_STOCK;
import static io.github.tuantha8203.ecommerce.app.order.application.CheckoutSagaState.STOCK_RESERVED;

import io.github.tuantha8203.ecommerce.app.order.application.port.in.CheckoutSagaUseCase;
import io.github.tuantha8203.ecommerce.app.order.application.port.out.CheckoutSagaStore;
import io.github.tuantha8203.ecommerce.app.order.application.port.out.OrderRepository;
import io.github.tuantha8203.ecommerce.app.order.event.OrderCancelled;
import java.time.Clock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * P47: orchestrator của saga checkout, phần nhận trả lời. Mỗi bước mở đầu bằng transition có điều kiện: trả lời trùng
 * hoặc đến muộn → transition false → bỏ qua (idempotent, không cần processed_events).
 */
@Service
class CheckoutSaga implements CheckoutSagaUseCase {

    private static final Logger log = LoggerFactory.getLogger(CheckoutSaga.class);

    private final CheckoutSagaStore sagas;
    private final OrderRepository orders;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    CheckoutSaga(CheckoutSagaStore sagas, OrderRepository orders, ApplicationEventPublisher events, Clock clock) {
        this.sagas = sagas;
        this.orders = orders;
        this.events = events;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void stockReserved(Long orderId) {
        if (!sagas.transition(orderId, RESERVING_STOCK, STOCK_RESERVED)) {
            log.info("Bỏ qua InventoryReserved của đơn {}: saga không ở RESERVING_STOCK", orderId);
            return;
        }
        log.info("Đơn {}: đã giữ hàng, chờ thanh toán", orderId);
    }

    @Override
    @Transactional
    public void stockRejected(Long orderId, String reason) {
        if (!sagas.transition(orderId, RESERVING_STOCK, CANCELLED)) {
            log.info("Bỏ qua InventoryRejected của đơn {}: saga không ở RESERVING_STOCK", orderId);
            return;
        }
        cancelOrder(orderId); // KHÔNG nhả hàng: inventory chưa giữ được gì
        log.warn("Đơn {} bị huỷ: inventory từ chối giữ hàng ({})", orderId, reason);
    }

    @Override
    @Transactional
    public void stockReleased(Long orderId) {
        if (!sagas.transition(orderId, RELEASING_STOCK, CANCELLED)) {
            log.info("Bỏ qua InventoryReleased của đơn {}: saga không ở RELEASING_STOCK", orderId);
            return;
        }
        cancelOrder(orderId); // hàng đã về kho (compensation xong)
        log.warn("Đơn {} bị huỷ: thanh toán thất bại, kho đã nhận lại hàng", orderId);
    }

    private void cancelOrder(Long orderId) {
        // FK checkout_saga → orders: có saga thì chắc chắn có đơn.
        var current = orders.findById(orderId)
                .orElseThrow(() -> new IllegalStateException("Có saga nhưng không thấy đơn " + orderId));
        var updated = orders.update(current.cancel());
        events.publishEvent(new OrderCancelled(updated.id(), updated.customerEmail(), clock.instant()));
    }
}
