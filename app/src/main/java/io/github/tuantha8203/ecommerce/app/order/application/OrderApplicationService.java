package io.github.tuantha8203.ecommerce.app.order.application;

import io.github.tuantha8203.ecommerce.app.order.application.port.in.FindOrdersUseCase;
import io.github.tuantha8203.ecommerce.app.order.application.port.in.PlaceOrderCommand;
import io.github.tuantha8203.ecommerce.app.order.application.port.in.PlaceOrderUseCase;
import io.github.tuantha8203.ecommerce.app.order.application.port.out.OrderAuditLog;
import io.github.tuantha8203.ecommerce.app.order.application.port.out.OrderRepository;
import io.github.tuantha8203.ecommerce.app.order.application.port.out.ProductCatalog;
import io.github.tuantha8203.ecommerce.app.order.application.port.out.StockReservation;
import io.github.tuantha8203.ecommerce.app.order.domain.Order;
import io.github.tuantha8203.ecommerce.app.order.domain.OrderLine;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ThreadLocalRandom;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Điều phối use case: lấy dữ liệu qua port ra, để domain quyết định, rồi lưu qua port ra.
 * Không biết JPA, MongoDB, HTTP, hay module nào cung cấp tồn kho.
 */
@Service
public class OrderApplicationService implements PlaceOrderUseCase, FindOrdersUseCase {

    static final int MAX_ATTEMPTS = 10;

    private static final Logger log = LoggerFactory.getLogger(OrderApplicationService.class);

    private final OrderRepository orders;
    private final ProductCatalog catalog;
    private final OrderAuditLog auditLog;
    private final StockReservation stock;
    private final TransactionTemplate transactions;

    public OrderApplicationService(OrderRepository orders, ProductCatalog catalog, OrderAuditLog auditLog, StockReservation stock, PlatformTransactionManager transactionManager) {
        this.orders = orders;
        this.catalog = catalog;
        this.auditLog = auditLog;
        this.stock = stock;
        this.transactions = new TransactionTemplate(transactionManager);
    }

    /**
     * KHÔNG @Transactional: lỗi tranh chấp làm hỏng transaction, nên vòng thử lại phải nằm NGOÀI transaction.
     * ConcurrencyFailureException là lớp cha của: xung đột version (optimistic), hết thời gian chờ khoá
     * và deadlock (pessimistic). Đều là lỗi TẠM THỜI: thử lại có thể thành công.
     */
    @Override
    public Order placeOrder(PlaceOrderCommand command) {
        auditLog.record(command.customerEmail(), "ORDER_REQUESTED"); // REQUIRES_NEW: một lần cho mỗi yêu cầu
        for (int attempt = 1; ; attempt++) {
            try {
                return transactions.execute(status -> placeOnce(command));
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
     * Một lần thử, trong MỘT transaction: dựng đơn, giữ hàng, lưu đơn.
     */
    private Order placeOnce(PlaceOrderCommand command) {
        List<OrderLine> lines = command.lines().stream().map(line -> OrderLine.of(catalog.findById(line.productId()).orElseThrow(() -> new OrderedProductNotFoundException(line.productId())), line.quantity())).toList();
        Order order = Order.place(command.customerEmail(), lines); // domain kiểm tra trước, rồi mới giữ hàng

        // Gộp các dòng cùng sản phẩm. TreeMap: luôn khoá theo productId TĂNG DẦN → hai đơn không thể
        // mỗi bên giữ một khoá rồi chờ khoá của bên kia (deadlock).
        Map<Long, Integer> quantities = new TreeMap<>();
        lines.forEach(line -> quantities.merge(line.productId(), line.quantity(), Integer::sum));
        quantities.forEach(stock::reserve);

        return orders.save(order);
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

    @Override
    @Transactional(readOnly = true)
    public Order getById(Long id) {
        return orders.findById(id).orElseThrow(() -> new OrderNotFoundException(id));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Order> findRecent(String customerEmail, int limit) {
        return orders.findRecentByCustomer(customerEmail, limit);
    }
}