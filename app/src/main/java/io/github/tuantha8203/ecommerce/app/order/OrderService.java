package io.github.tuantha8203.ecommerce.app.order;

import io.github.tuantha8203.ecommerce.app.catalog.Product;
import io.github.tuantha8203.ecommerce.app.catalog.ProductService;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final OrderAuditService auditService;
    private final ProductService productService;

    public OrderService(OrderRepository orderRepository, OrderItemRepository orderItemRepository, OrderAuditService auditService, ProductService productService) {
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
        this.auditService = auditService;
        this.productService = productService;
    }

    /**
     * Một transaction cho cả đơn: INSERT orders → với mỗi dòng: SELECT products, INSERT order_items
     * → UPDATE tổng tiền. Bất kỳ RuntimeException nào ở giữa → rollback TẤT CẢ.
     */
    @Transactional
    public OrderResponse create(CreateOrderRequest request) {
        // Transaction riêng (REQUIRES_NEW): còn lại kể cả khi đơn thất bại
        auditService.record(request.customerEmail(), "ORDER_REQUESTED");

        // IDENTITY → Hibernate INSERT ngay để lấy id, dòng này đã nằm trong database (chưa commit)
        Order order = orderRepository.save(new Order(request.customerEmail()));

        List<OrderItem> items = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        for (CreateOrderRequest.Line line : request.items()) {
            // Không có sản phẩm → ProductNotFoundException (RuntimeException) → rollback cả các INSERT phía trên
            Product product = productService.getById(line.productId());
            OrderItem item = orderItemRepository.save(new OrderItem(order, product.getId(), product.getSku(), product.getPrice(), line.quantity()));
            items.add(item);
            total = total.add(item.lineTotal());
        }

        order.changeTotal(total); // không cần save(): dirty checking
        return OrderResponse.from(order, items);
    }

    @Transactional(readOnly = true)
    public OrderResponse getById(Long id) {
        Order order = orderRepository.findById(id).orElseThrow(() -> new OrderNotFoundException(id));
        return OrderResponse.from(order, orderItemRepository.findByOrderIdOrderByIdAsc(id));
    }
}