package io.github.tuantha8203.ecommerce.app.inventory.internal;

/**
 * Cách chống ghi đè khi giữ hàng. Đọc từ inventory.locking (không phân biệt hoa thường).
 */
enum LockingMode {

    /**
     * P26: không khoá; UPDATE kèm "AND version = ?", xung đột thì làm lại.
     */
    OPTIMISTIC,

    /**
     * P27: SELECT … FOR UPDATE; transaction khác muốn khoá cùng dòng phải chờ.
     */
    PESSIMISTIC
}
