package io.github.tuantha8203.ecommerce.app.inventory;

/**
 * API của module inventory cho module khác. Mọi thao tác chạy TRONG transaction của người gọi.
 * Sản phẩm chưa khai báo tồn kho thì không giới hạn (không quản lý kho): các thao tác không làm gì.
 */
public interface Inventory {

    /**
     * Giữ hàng: available → reserved.
     *
     * @throws InsufficientStockException nếu available < quantity
     */
    void reserve(Long productId, int quantity);

    /**
     * Nhả hàng đã giữ (huỷ đơn): reserved → available.
     */
    void release(Long productId, int quantity);

    /**
     * Xuất kho hàng đã giữ (giao đơn): reserved giảm, hàng rời kho.
     */
    void fulfill(Long productId, int quantity);
}
