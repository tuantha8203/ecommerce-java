/**
 * Sự kiện của module order: phần DUY NHẤT của order mà module khác (notification, sau này Kafka) được thấy để lắng nghe.
 *
 * @NamedInterface: module khác khai báo allowedDependencies = "order :: events".
 */
@NamedInterface("events")
package io.github.tuantha8203.ecommerce.app.order.event;

import org.springframework.modulith.NamedInterface;
