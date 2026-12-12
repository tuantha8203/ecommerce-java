/**
 * P45: hạ tầng messaging dùng chung cho consumer Kafka: chống trùng (ProcessedEvents), lỗi "vĩnh viễn"
 * (InvalidEventException), retry + Dead Letter Topic (KafkaErrorHandlingConfig).
 * Không phụ thuộc module nghiệp vụ nào: notification, analytics… phụ thuộc vào nó, không có chiều ngược lại.
 */
@ApplicationModule(
        displayName = "Messaging",
        allowedDependencies = {})
package io.github.tuantha8203.ecommerce.app.messaging;

import org.springframework.modulith.ApplicationModule;
