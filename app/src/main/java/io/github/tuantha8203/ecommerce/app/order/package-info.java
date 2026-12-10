/**
 * Module Order: đặt và xem đơn hàng (PostgreSQL), kiến trúc hexagonal (P21), aggregate (P22).
 * - catalog: tra giá CHỈ qua ProductLookup.
 * - inventory: giữ/nhả/xuất hàng qua Inventory, trong cùng transaction với đơn.
 * - payment: thu tiền qua Payments (P30).
 * - notification: OrderConfirmationService (demo DI P03); P31 sẽ thay bằng domain event.
 */
@ApplicationModule(displayName = "Order", allowedDependencies = {"catalog", "inventory", "payment", "notification", "shared"})
package io.github.tuantha8203.ecommerce.app.order;

import org.springframework.modulith.ApplicationModule;