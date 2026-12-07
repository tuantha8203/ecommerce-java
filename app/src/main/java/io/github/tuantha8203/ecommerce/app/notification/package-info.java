/**
 * Module Notification: gửi thông báo (demo DI P03: ConsoleNotificationSender, EmailNotificationSender).
 * API công khai: NotificationSender. Không phụ thuộc module nghiệp vụ nào.
 */
@ApplicationModule(displayName = "Notification", allowedDependencies = {})
package io.github.tuantha8203.ecommerce.app.notification;

import org.springframework.modulith.ApplicationModule;