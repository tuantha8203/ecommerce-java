/**
 * Module Order: đặt và xem đơn hàng (PostgreSQL), kiến trúc hexagonal (P21), aggregate (P22).
 * - catalog: tra giá CHỈ qua ProductLookup.
 * - inventory: giữ/nhả/xuất hàng qua Inventory, trong cùng transaction với đơn.
 * - payment: thu tiền qua Payments (P30).
 * Từ P31 order KHÔNG gọi notification: nó phát sự kiện (order.event), ai cần thì tự lắng nghe.
 */
@ApplicationModule(
        displayName = "Order",
        allowedDependencies = {"catalog", "inventory", "payment", "shared", "messaging"})
package io.github.tuantha8203.ecommerce.app.order;

import org.springframework.modulith.ApplicationModule;
