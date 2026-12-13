/**
 * Module Inventory: tồn kho trong PostgreSQL, chống bán quá số lượng bằng optimistic locking (@Version).
 * API công khai: Inventory, InsufficientStockException. Cài đặt nằm trong inventory.internal.
 * - catalog: kiểm tra sản phẩm tồn tại khi admin khai báo tồn kho.
 * - shared: ResourceNotFoundException.
 */
@ApplicationModule(
        displayName = "Inventory",
        allowedDependencies = {"catalog", "shared", "messaging"})
package io.github.tuantha8203.ecommerce.app.inventory;

import org.springframework.modulith.ApplicationModule;
