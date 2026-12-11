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
 * Vòng đời một đơn vị hàng: available —reserve→ reserved —fulfill→ (rời kho), hoặc reserved —release→ available.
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

    protected StockItem() {}

    StockItem(Long productId, int available, Instant now) {
        requireNotNegative(available);
        this.productId = productId;
        this.available = available;
        this.updatedAt = now;
    }

    void reserve(int quantity, Instant now) {
        requirePositive(quantity);
        if (quantity > available) {
            throw new InsufficientStockException(productId, quantity, available);
        }
        available -= quantity;
        reserved += quantity;
        updatedAt = now;
    }

    /**
     * Huỷ đơn: hàng đang giữ quay lại để bán.
     */
    void release(int quantity, Instant now) {
        requireReserved(quantity);
        reserved -= quantity;
        available += quantity;
        updatedAt = now;
    }

    /**
     * Giao đơn: hàng đang giữ rời kho.
     */
    void fulfill(int quantity, Instant now) {
        requireReserved(quantity);
        reserved -= quantity;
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

    private void requireReserved(int quantity) {
        requirePositive(quantity);
        if (quantity > reserved) {
            // Không phải lỗi của khách: dữ liệu kho lệch với đơn hàng. Báo to để phát hiện sớm.
            throw new IllegalStateException(
                    "Sản phẩm id = %d chỉ đang giữ %d, không thể nhả/xuất %d".formatted(productId, reserved, quantity));
        }
    }

    private static void requirePositive(int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Số lượng phải lớn hơn 0");
        }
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
