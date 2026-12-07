package io.github.tuantha8203.ecommerce.app.inventory.internal;

import io.github.tuantha8203.ecommerce.app.inventory.InsufficientStockException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;

/**
 * Tồn kho của một sản phẩm. @Version: Hibernate thêm "AND version = ?" vào mọi UPDATE và tăng version lên 1.
 * Ai ghi sau mà dựa trên version cũ thì UPDATE khớp 0 dòng → OptimisticLockException.
 */
@Entity
@Table(name = "stock_items")
public class StockItem {

    @Id
    @Column(name = "product_id")
    private Long productId;

    @Column(nullable = false)
    private int available;

    @Column(nullable = false)
    private int reserved;

    /**
     * Kiểu wrapper: null nghĩa là entity mới → Spring Data gọi persist (INSERT) thay vì merge.
     */
    @Version
    private Long version;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected StockItem() {
    }

    StockItem(Long productId, int available, Instant now) {
        requireNotNegative(available);
        this.productId = productId;
        this.available = available;
        this.updatedAt = now;
    }

    void reserve(int quantity, Instant now) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Số lượng giữ phải lớn hơn 0");
        }
        if (quantity > available) {
            throw new InsufficientStockException(productId, quantity, available);
        }
        available -= quantity;
        reserved += quantity;
        updatedAt = now;
    }

    /**
     * Admin đặt số hàng có thể bán (nhập hàng, kiểm kê). Hàng đang giữ không đổi.
     */
    void setAvailable(int available, Instant now) {
        requireNotNegative(available);
        this.available = available;
        this.updatedAt = now;
    }

    private static void requireNotNegative(int available) {
        if (available < 0) {
            throw new IllegalArgumentException("Tồn kho không được âm");
        }
    }

    Long productId() {
        return productId;
    }

    int available() {
        return available;
    }

    int reserved() {
        return reserved;
    }

    Long version() {
        return version;
    }
}