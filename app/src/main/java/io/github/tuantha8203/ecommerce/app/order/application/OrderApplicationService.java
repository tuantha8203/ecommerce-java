package io.github.tuantha8203.ecommerce.app.order.application;

import io.github.tuantha8203.ecommerce.app.order.application.port.in.FindOrdersUseCase;
import io.github.tuantha8203.ecommerce.app.order.application.port.in.PlaceOrderCommand;
import io.github.tuantha8203.ecommerce.app.order.application.port.in.PlaceOrderUseCase;
import io.github.tuantha8203.ecommerce.app.order.application.port.out.OrderAuditLog;
import io.github.tuantha8203.ecommerce.app.order.application.port.out.OrderRepository;
import io.github.tuantha8203.ecommerce.app.order.application.port.out.ProductCatalog;
import io.github.tuantha8203.ecommerce.app.order.domain.Order;
import io.github.tuantha8203.ecommerce.app.order.domain.OrderLine;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Điều phối use case: lấy dữ liệu qua port ra, để domain quyết định, rồi lưu qua port ra.
 * Không biết JPA, MongoDB, HTTP. Được phép dùng @Service/@Transactional (lựa chọn thực dụng, xem learn note).
 */
@Service
public class OrderApplicationService implements PlaceOrderUseCase, FindOrdersUseCase {

    private final OrderRepository orders;
    private final ProductCatalog catalog;
    private final OrderAuditLog auditLog;

    public OrderApplicationService(OrderRepository orders, ProductCatalog catalog, OrderAuditLog auditLog) {
        this.orders = orders;
        this.catalog = catalog;
        this.auditLog = auditLog;
    }

    @Override
    @Transactional
    public Order placeOrder(PlaceOrderCommand command) {
        auditLog.record(command.customerEmail(), "ORDER_REQUESTED");

        // Dựng cả đơn trong bộ nhớ trước: sản phẩm không tồn tại → lỗi TRƯỚC khi ghi bất cứ gì
        List<OrderLine> lines = command.lines().stream().map(line -> OrderLine.of(catalog.findById(line.productId()).orElseThrow(() -> new OrderedProductNotFoundException(line.productId())), line.quantity())).toList();

        return orders.save(Order.place(command.customerEmail(), lines));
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