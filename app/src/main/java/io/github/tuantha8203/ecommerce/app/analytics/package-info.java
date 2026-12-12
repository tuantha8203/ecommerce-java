/**
 * P44/P45: thống kê đơn hàng dựng từ sự kiện trên Kafka (read model order_analytics).
 * Chỉ biết topic order.events và hình dạng JSON: KHÔNG phụ thuộc module order, như một service tách rời.
 */
@ApplicationModule(displayName = "Analytics", allowedDependencies = "messaging")
package io.github.tuantha8203.ecommerce.app.analytics;

import org.springframework.modulith.ApplicationModule;
