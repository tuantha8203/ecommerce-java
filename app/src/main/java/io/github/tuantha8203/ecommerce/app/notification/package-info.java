/**
 * Module Notification: gửi thông báo. NotificationSender chọn theo profile (Console khi dev, Email khi prod; demo DI P03).
 * Từ P31 lắng nghe sự kiện của order (OrderEmailNotifier) thay vì bị order gọi trực tiếp.
 * Chỉ được thấy các SỰ KIỆN của order (named interface "events"), không thấy phần nào khác của order.
 */
@ApplicationModule(
        displayName = "Notification",
        // P45: + messaging (chống trùng ProcessedEvents, InvalidEventException → DLT)
        allowedDependencies = {"order :: events", "messaging"})
package io.github.tuantha8203.ecommerce.app.notification;

import org.springframework.modulith.ApplicationModule;
