package io.github.tuantha8203.ecommerce.app.inventory;

/**
 * API của module inventory cho module khác.
 */
public interface Inventory {

    /**
     * Giữ hàng: chuyển quantity từ available sang reserved, TRONG transaction của người gọi.
     * Sản phẩm chưa khai báo tồn kho thì không giới hạn (không quản lý kho), không làm gì.
     * Xung đột với transaction khác chỉ lộ ra lúc commit, dưới dạng OptimisticLockingFailureException.
     *
     * @throws InsufficientStockException nếu available < quantity
     */
    void reserve(Long productId, int quantity);
}