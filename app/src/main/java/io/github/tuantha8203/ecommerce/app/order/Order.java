package io.github.tuantha8203.ecommerce.app.order;

import jakarta.persistence.*;
import org.hibernate.annotations.BatchSize;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Entity
@Table(name = "orders")
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "customer_email", nullable = false, length = 254)
    private String customerEmail;

    @Column(name = "total_amount", nullable = false, precision = 14, scale = 0)
    private BigDecimal totalAmount;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    /**
     * Phía "nghịch" của quan hệ: cột order_id nằm ở order_items (OrderItem.order là phía sở hữu).
     *
     * @OneToMany mặc định LAZY: chỉ SELECT order_items khi có người đọc danh sách này.
     */
    @OneToMany(mappedBy = "order")
    @OrderBy("id")
    @BatchSize(size = 50) // lần đầu cần dòng hàng của MỘT đơn → nạp luôn cho tối đa 50 đơn đang chờ, trong MỘT câu
    private List<OrderItem> items = new ArrayList<>();

    protected Order() {
    }

    public Order(String customerEmail) {
        this.customerEmail = customerEmail;
        this.totalAmount = BigDecimal.ZERO;
    }

    /**
     * Gọi khi đã cộng xong các dòng hàng. Entity đang managed → UPDATE khi commit (dirty checking, P11).
     */
    void changeTotal(BigDecimal totalAmount) {
        this.totalAmount = totalAmount;
    }

    public Long getId() {
        return id;
    }

    public String getCustomerEmail() {
        return customerEmail;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    /**
     * Giữ hai phía đồng bộ trong bộ nhớ. Không sinh SQL: phía nghịch không được ghi xuống database.
     */
    void addItem(OrderItem item) {
        items.add(item);
    }

    public List<OrderItem> getItems() {
        return Collections.unmodifiableList(items);
    }
}