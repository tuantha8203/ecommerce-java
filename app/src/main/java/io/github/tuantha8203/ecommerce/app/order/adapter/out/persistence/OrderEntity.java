package io.github.tuantha8203.ecommerce.app.order.adapter.out.persistence;

import io.github.tuantha8203.ecommerce.app.order.domain.Order;
import io.github.tuantha8203.ecommerce.app.order.domain.OrderLine;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Currency;
import java.util.List;

import org.hibernate.annotations.BatchSize;

/**
 * Hình dạng của bảng orders, CHỈ dùng trong adapter. Domain không biết class này tồn tại.
 * Money được "trải phẳng" thành 2 cột: total_amount + currency.
 */
@Entity
@Table(name = "orders")
public class OrderEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "customer_email", nullable = false, length = 254)
    private String customerEmail;

    /**
     * Lưu thừa để query/báo cáo bằng SQL; domain luôn tính lại từ các dòng.
     */
    @Column(name = "total_amount", nullable = false, precision = 14, scale = 0)
    private BigDecimal totalAmount;

    /**
     * ISO 4217 (V8). Dòng hàng không có cột riêng: cùng tiền tệ với đơn là bất biến của aggregate.
     */
    @Column(nullable = false, length = 3)
    private String currency;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    /**
     * cascade PERSIST: lưu đơn mới là lưu luôn các dòng hàng.
     */
    @OneToMany(mappedBy = "order", cascade = CascadeType.PERSIST)
    @OrderBy("id")
    @BatchSize(size = 50)
    private List<OrderItemEntity> items = new ArrayList<>();

    protected OrderEntity() {
    }

    private OrderEntity(String customerEmail, BigDecimal totalAmount, String currency) {
        this.customerEmail = customerEmail;
        this.totalAmount = totalAmount;
        this.currency = currency;
    }

    static OrderEntity fromDomain(Order order) {
        OrderEntity entity = new OrderEntity(order.customerEmail(), order.total().amount(),
                order.currency().getCurrencyCode());
        for (OrderLine line : order.lines()) {
            entity.items.add(new OrderItemEntity(entity, line));
        }
        return entity;
    }

    Order toDomain() {
        Currency orderCurrency = Currency.getInstance(currency);
        return Order.restore(id, customerEmail, items.stream().map(item -> item.toDomain(orderCurrency)).toList());
    }

    /**
     * Chỉ để minh hoạ dirty checking trong PersistenceContextTest (P11).
     */
    void changeTotal(BigDecimal totalAmount) {
        this.totalAmount = totalAmount;
    }

    public Long getId() {
        return id;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public List<OrderItemEntity> getItems() {
        return Collections.unmodifiableList(items);
    }
}