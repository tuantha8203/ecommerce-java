package io.github.tuantha8203.ecommerce.app.order.adapter.out.persistence;

import io.github.tuantha8203.ecommerce.app.order.domain.Money;
import io.github.tuantha8203.ecommerce.app.order.domain.OrderLine;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.util.Currency;

@Entity
@Table(name = "order_items")
public class OrderItemEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private OrderEntity order;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Column(nullable = false, length = 32)
    private String sku;

    @Column(name = "unit_price", nullable = false, precision = 12, scale = 0)
    private BigDecimal unitPrice;

    @Column(nullable = false)
    private int quantity;

    protected OrderItemEntity() {
    }

    OrderItemEntity(OrderEntity order, OrderLine line) {
        this.order = order;
        this.productId = line.productId();
        this.sku = line.sku();
        this.unitPrice = line.unitPrice().amount();
        this.quantity = line.quantity();
    }

    /**
     * Tiền tệ đến từ đơn: dòng hàng không tự lưu tiền tệ.
     */
    OrderLine toDomain(Currency currency) {
        return new OrderLine(productId, sku, Money.of(unitPrice, currency), quantity);
    }

    public Long getId() {
        return id;
    }
}