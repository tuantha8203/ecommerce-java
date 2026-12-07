/**
 * Module Order: đặt và xem đơn hàng (PostgreSQL), kiến trúc hexagonal (P21), aggregate (P22).
 * - catalog: tra giá CHỈ qua ProductLookup.
 * - notification: OrderConfirmationService (demo DI P03) gọi NotificationSender trực tiếp.
 * P31 sẽ thay bằng domain event: order phát sự kiện, notification tự lắng nghe, nên order không còn cần biết notification.
 * Module khác chưa cần gọi order; khi cần sẽ mở port vào bằng @NamedInterface.
 */
@ApplicationModule(displayName = "Order", allowedDependencies = {"catalog", "notification", "shared"})
package io.github.tuantha8203.ecommerce.app.order;

import org.springframework.modulith.ApplicationModule;