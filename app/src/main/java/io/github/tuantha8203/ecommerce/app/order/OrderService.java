package io.github.tuantha8203.ecommerce.app.order;

import io.github.tuantha8203.ecommerce.app.catalog.ProductService;

import java.math.BigDecimal;
import java.util.List;

import io.github.tuantha8203.ecommerce.app.catalog.mongo.ProductDocument;
import org.springframework.data.domain.Limit;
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
        auditService.record(request.customerEmail(), "ORDER_REQUESTED");

        Order order = orderRepository.save(new Order(request.customerEmail()));

        BigDecimal total = BigDecimal.ZERO;
        for (CreateOrderRequest.Line line : request.items()) {
            ProductDocument product = productService.getById(line.productId());
            OrderItem item = orderItemRepository.save(new OrderItem(order, product.id(), product.sku(), product.price(), line.quantity()));
            order.addItem(item); // giữ order.items khớp với database ngay trong persistence context này
            total = total.add(item.lineTotal());
        }

        order.changeTotal(total);
        return OrderResponse.from(order);
    }

    /**
     * Đơn gần nhất của một khách, mới nhất trước, kèm dòng hàng.
     */
    @Transactional(readOnly = true)
    public List<OrderResponse> findRecent(OrderListQuery query) {
        List<Order> orders = orderRepository.findByCustomerEmailOrderByIdDesc(query.customerEmail(), Limit.of(query.sizeOrDefault()));
        return orders.stream().map(OrderResponse::from).toList(); // getItems() ở đây → N+1 (bước 6)
    }

    @Transactional(readOnly = true)
    public OrderResponse getById(Long id) {
        return orderRepository.findWithItemsById(id).map(OrderResponse::from).orElseThrow(() -> new OrderNotFoundException(id));
    }
}