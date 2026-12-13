package io.github.tuantha8203.ecommerce.app.order.application;

import io.github.tuantha8203.ecommerce.app.order.application.port.in.ChangeOrderStatusUseCase;
import io.github.tuantha8203.ecommerce.app.order.application.port.in.FindOrdersUseCase;
import io.github.tuantha8203.ecommerce.app.order.application.port.in.PayOrderCommand;
import io.github.tuantha8203.ecommerce.app.order.application.port.in.PayOrderResult;
import io.github.tuantha8203.ecommerce.app.order.application.port.in.PayOrderUseCase;
import io.github.tuantha8203.ecommerce.app.order.application.port.in.PlaceOrderCommand;
import io.github.tuantha8203.ecommerce.app.order.application.port.in.PlaceOrderResult;
import io.github.tuantha8203.ecommerce.app.order.application.port.in.PlaceOrderUseCase;
import io.github.tuantha8203.ecommerce.app.order.application.port.out.CheckoutCommands;
import io.github.tuantha8203.ecommerce.app.order.application.port.out.CheckoutSagaStore;
import io.github.tuantha8203.ecommerce.app.order.application.port.out.IdempotencyStore;
import io.github.tuantha8203.ecommerce.app.order.application.port.out.OrderAuditLog;
import io.github.tuantha8203.ecommerce.app.order.application.port.out.OrderRepository;
import io.github.tuantha8203.ecommerce.app.order.application.port.out.PaymentGateway;
import io.github.tuantha8203.ecommerce.app.order.application.port.out.PaymentGateway.PaymentOutcome;
import io.github.tuantha8203.ecommerce.app.order.application.port.out.ProductCatalog;
import io.github.tuantha8203.ecommerce.app.order.application.port.out.StockReservation;
import io.github.tuantha8203.ecommerce.app.order.application.promotion.PromotionCatalog;
import io.github.tuantha8203.ecommerce.app.order.domain.Order;
import io.github.tuantha8203.ecommerce.app.order.domain.OrderLine;
import io.github.tuantha8203.ecommerce.app.order.domain.Promotion;
import io.github.tuantha8203.ecommerce.app.order.event.OrderCancelled;
import io.github.tuantha8203.ecommerce.app.order.event.OrderCreated;
import io.github.tuantha8203.ecommerce.app.order.event.OrderDelivered;
import io.github.tuantha8203.ecommerce.app.order.event.OrderPaid;
import io.github.tuantha8203.ecommerce.app.order.event.OrderShipped;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.concurrent.ThreadLocalRandom;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Điều phối use case: lấy dữ liệu qua port ra, để domain quyết định, rồi lưu qua port ra.
 * Không biết JPA, MongoDB, HTTP, hay module nào cung cấp tồn kho, thanh toán, hay ai lắng nghe sự kiện.
 * Sự kiện được phát TRONG transaction; người nghe dùng @TransactionalEventListener sẽ chỉ nhận được sau commit.
 */
@Service
public class OrderApplicationService
        implements PlaceOrderUseCase, FindOrdersUseCase, ChangeOrderStatusUseCase, PayOrderUseCase {

    static final int MAX_ATTEMPTS = 10;

    private static final Logger log = LoggerFactory.getLogger(OrderApplicationService.class);

    private final OrderRepository orders;
    private final ProductCatalog catalog;
    private final OrderAuditLog auditLog;
    private final StockReservation stock;
    private final CheckoutSagaStore sagas;
    private final CheckoutCommands checkoutCommands;
    private final IdempotencyStore idempotency;
    private final PromotionCatalog promotions;
    private final PaymentGateway payments;
    private final ApplicationEventPublisher events;
    private final Clock clock;
    private final TransactionTemplate transactions;

    public OrderApplicationService(
            OrderRepository orders,
            ProductCatalog catalog,
            OrderAuditLog auditLog,
            StockReservation stock,
            CheckoutSagaStore sagas,
            CheckoutCommands checkoutCommands,
            IdempotencyStore idempotency,
            PromotionCatalog promotions,
            PaymentGateway payments,
            ApplicationEventPublisher events,
            Clock clock,
            PlatformTransactionManager transactionManager) {
        this.orders = orders;
        this.catalog = catalog;
        this.auditLog = auditLog;
        this.stock = stock;
        this.sagas = sagas;
        this.checkoutCommands = checkoutCommands;
        this.idempotency = idempotency;
        this.promotions = promotions;
        this.payments = payments;
        this.events = events;
        this.clock = clock;
        this.transactions = new TransactionTemplate(transactionManager);
    }

    // ---------------------------------------------------------------- đặt hàng (P26–P28, P30: khuyến mãi)

    /**
     * KHÔNG @Transactional: lỗi tranh chấp làm hỏng transaction, nên vòng thử lại phải nằm NGOÀI transaction.
     * Hai loại lỗi được thử lại:
     * - ConcurrencyFailureException (xung đột version, chờ khoá quá lâu, deadlock): chờ rồi làm lại.
     * - ConcurrentIdempotentRequestException (request trùng khoá đã commit trước): làm lại NGAY.
     * Lần thử bị rollback cũng đã phát OrderCreated, nhưng sự kiện đó bị bỏ cùng transaction: không ai nhận.
     */
    @Override
    public PlaceOrderResult place(PlaceOrderCommand command) {
        auditLog.record(command.customerEmail(), "ORDER_REQUESTED"); // REQUIRES_NEW: một lần cho mỗi yêu cầu
        String fingerprint = command.idempotencyKey() == null ? null : RequestFingerprint.of(command);
        for (int attempt = 1; ; attempt++) {
            try {
                return transactions.execute(status -> placeOnce(command, fingerprint));
            } catch (ConcurrentIdempotentRequestException e) {
                if (attempt >= MAX_ATTEMPTS) {
                    throw new OrderConflictException(attempt, e);
                }
                log.info("Request trùng Idempotency-Key vừa được xử lý xong, lấy lại kết quả (lần {})", attempt + 1);
            } catch (ConcurrencyFailureException e) {
                if (attempt >= MAX_ATTEMPTS) {
                    throw new OrderConflictException(attempt, e);
                }
                log.info("Xung đột tồn kho ({}), thử lại lần {}", e.getClass().getSimpleName(), attempt + 1);
                backOff(attempt);
            }
        }
    }

    /**
     * Một lần thử, trong MỘT transaction.
     */
    private PlaceOrderResult placeOnce(PlaceOrderCommand command, String fingerprint) {
        String key = command.idempotencyKey();
        if (key != null) {
            Optional<PlaceOrderResult> replay = replay(command.customerEmail(), key, fingerprint);
            if (replay.isPresent()) {
                return replay.get(); // không giữ hàng, không tạo đơn, KHÔNG phát sự kiện (không gửi email lần 2)
            }
        }

        List<OrderLine> lines = command.lines().stream()
                .map(line -> OrderLine.of(
                        catalog.findById(line.productId())
                                .orElseThrow(() -> new OrderedProductNotFoundException(line.productId())),
                        line.quantity()))
                .toList();
        Order order = Order.place(command.customerEmail(), lines); // domain kiểm tra trước, rồi mới giữ hàng

        if (command.promoCode() != null) {
            // Strategy: chọn theo mã, KHÔNG có if/switch theo từng loại khuyến mãi ở đây
            Promotion promotion = promotions
                    .find(command.promoCode())
                    .orElseThrow(() -> new UnknownPromotionException(command.promoCode()));
            order = order.applyPromotion(promotion.code(), promotion.discountFor(order));
        }

        Order saved = orders.save(order); // IDENTITY → INSERT ngay, FK của checkout_saga thấy được đơn
        // P47: không giữ hàng đồng bộ nữa. Mở saga + gửi lệnh ReserveStock (outbox), CÙNG transaction với đơn:
        // commit thì có đủ đơn + saga + lệnh; rollback thì không có gì.
        sagas.start(saved.id(), CheckoutSagaState.RESERVING_STOCK);
        checkoutCommands.reserveStock(saved.id(), quantitiesByProduct(lines));
        events.publishEvent(new OrderCreated(
                saved.id(),
                saved.customerEmail(),
                saved.total().amount(),
                saved.currency().getCurrencyCode(),
                clock.instant()));
        if (key != null) {
            // Cùng transaction với đơn: commit thì có cả hai, rollback thì không có cái nào (kể cả sự kiện ở trên)
            idempotency.save(command.customerEmail(), key, fingerprint, saved.id());
        }
        return new PlaceOrderResult(saved, false);
    }

    private Optional<PlaceOrderResult> replay(String customerEmail, String key, String fingerprint) {
        return idempotency.find(customerEmail, key).map(stored -> {
            if (!stored.requestHash().equals(fingerprint)) {
                throw new IdempotencyKeyReusedException(key);
            }
            Order existing =
                    orders.findById(stored.orderId()).orElseThrow(() -> new OrderNotFoundException(stored.orderId()));
            return new PlaceOrderResult(existing, true);
        });
    }

    /**
     * Chờ ngẫu nhiên, tăng dần theo số lần thử: các luồng xung đột không cùng lúc thử lại rồi lại đụng nhau.
     */
    private static void backOff(int attempt) {
        try {
            Thread.sleep(ThreadLocalRandom.current().nextLong(5, 20) * attempt);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new OrderConflictException(attempt, e);
        }
    }

    // ---------------------------------------------------------------- thanh toán (P30)

    /**
     * 1) Domain kiểm tra TRƯỚC: đơn đã thanh toán/đã huỷ thì không bao giờ gọi tới cổng thanh toán.
     * 2) Thu tiền qua port (phương thức do strategy bên payment xử lý).
     * 3) Bị từ chối: ném PaymentDeclinedException NHƯNG vẫn commit (noRollbackFor) → lần thử DECLINED được lưu.
     * Không phát OrderPaid khi bị từ chối.
     */
    @Override
    @Transactional(noRollbackFor = PaymentDeclinedException.class)
    public PayOrderResult payOrder(PayOrderCommand command) {
        ensureCheckoutSettled(command.orderId());
        Order current = load(command.orderId());
        Order paid = current.pay();
        PaymentOutcome outcome = payments.pay(current.id(), current.total(), command.method(), command.paymentToken());
        if (!outcome.accepted()) {
            startCompensation(current);
            throw new PaymentDeclinedException(outcome.paymentId(), outcome.message());
        }
        Order updated = orders.update(paid);
        completeSaga(current.id());
        publishPaid(updated, outcome.method());
        return new PayOrderResult(updated, outcome.paymentId(), outcome.method(), outcome.status(), outcome.message());
    }

    // ---------------------------------------------------------------- vòng đời (P29)
    // Mỗi bước: đọc đơn → domain kiểm tra bước chuyển (TRƯỚC khi đụng tới kho) → việc kèm theo → lưu → phát sự kiện.
    // Không thử lại: hai thao tác đổi trạng thái cùng lúc thì bên thua nhận 409, tải lại rồi quyết định tiếp.

    /**
     * Admin xác nhận thủ công (ví dụ chuyển khoản đã đối soát). Khách thanh toán qua payOrder.
     */
    @Override
    @Transactional
    public Order pay(Long orderId) {
        ensureCheckoutSettled(orderId);
        Order updated = orders.update(load(orderId).pay());
        completeSaga(orderId);
        publishPaid(updated, "MANUAL");
        return updated;
    }

    @Override
    @Transactional
    public Order ship(Long orderId) {
        Order current = load(orderId);
        Order shipped = current.ship();
        quantitiesByProduct(current.lines()).forEach(stock::fulfill); // hàng đang giữ rời kho
        Order updated = orders.update(shipped);
        events.publishEvent(new OrderShipped(updated.id(), updated.customerEmail(), clock.instant()));
        return updated;
    }

    @Override
    @Transactional
    public Order deliver(Long orderId) {
        Order updated = orders.update(load(orderId).deliver());
        events.publishEvent(new OrderDelivered(updated.id(), updated.customerEmail(), clock.instant()));
        return updated;
    }

    @Override
    @Transactional
    public Order cancel(Long orderId) {
        ensureCheckoutSettled(orderId);
        Order current = load(orderId);
        Order cancelled = current.cancel();
        quantitiesByProduct(current.lines()).forEach(stock::release); // nhả hàng đã giữ
        Order updated = orders.update(cancelled);
        closeSagaOnCancel(orderId);
        events.publishEvent(new OrderCancelled(updated.id(), updated.customerEmail(), clock.instant()));
        return updated;
    }

    private void publishPaid(Order order, String paymentMethod) {
        events.publishEvent(new OrderPaid(
                order.id(),
                order.customerEmail(),
                order.total().amount(),
                order.currency().getCurrencyCode(),
                paymentMethod,
                clock.instant()));
    }

    /** P47: chặn thao tác khi saga đang chờ một bên tham gia trả lời. Không có saga (đơn trước P47) → cho qua. */
    private void ensureCheckoutSettled(Long orderId) {
        if (sagas.stateOf(orderId).filter(CheckoutSagaState::inFlight).isPresent()) {
            throw new CheckoutInProgressException(orderId);
        }
    }

    /** P47: thanh toán xong → saga kết thúc thành công. Đơn trước P47 không có saga → transition false, bỏ qua. */
    private void completeSaga(Long orderId) {
        sagas.transition(orderId, CheckoutSagaState.STOCK_RESERVED, CheckoutSagaState.COMPLETED);
    }

    /**
     * P47: compensation khi thanh toán thất bại – nhả hàng qua saga (ReleaseStock); đơn bị huỷ khi inventory trả lời
     * InventoryReleased. Chạy trong transaction của payOrder (noRollbackFor PaymentDeclinedException) → commit CÙNG lần
     * ghi nhận thanh toán thất bại. Đơn trước P47 (không có saga): giữ hành vi cũ, đơn vẫn PENDING.
     */
    private void startCompensation(Order order) {
        if (sagas.transition(order.id(), CheckoutSagaState.STOCK_RESERVED, CheckoutSagaState.RELEASING_STOCK)) {
            checkoutCommands.releaseStock(order.id(), quantitiesByProduct(order.lines()));
        }
    }

    /** P47: huỷ đơn (đã nhả hàng đồng bộ) → đóng saga để trả lời đến muộn bị bỏ qua. */
    private void closeSagaOnCancel(Long orderId) {
        sagas.stateOf(orderId)
                .filter(state -> state == CheckoutSagaState.STOCK_RESERVED || state == CheckoutSagaState.COMPLETED)
                .ifPresent(state -> sagas.transition(orderId, state, CheckoutSagaState.CANCELLED));
    }

    private Order load(Long orderId) {
        return orders.findById(orderId).orElseThrow(() -> new OrderNotFoundException(orderId));
    }

    /**
     * Gộp các dòng cùng sản phẩm. TreeMap: luôn khoá kho theo productId TĂNG DẦN (ADR-003) → không deadlock.
     */
    private static Map<Long, Integer> quantitiesByProduct(List<OrderLine> lines) {
        Map<Long, Integer> quantities = new TreeMap<>();
        lines.forEach(line -> quantities.merge(line.productId(), line.quantity(), Integer::sum));
        return quantities;
    }

    // ---------------------------------------------------------------- đọc

    @Override
    @Transactional(readOnly = true)
    public Order getById(Long id) {
        return load(id);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Order> findRecent(String customerEmail, int limit) {
        return orders.findRecentByCustomer(customerEmail, limit);
    }
}
