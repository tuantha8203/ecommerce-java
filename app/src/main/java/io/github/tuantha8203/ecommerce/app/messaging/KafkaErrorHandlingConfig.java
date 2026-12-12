package io.github.tuantha8203.ecommerce.app.messaging;

import org.apache.kafka.clients.admin.NewTopic;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;
import tools.jackson.core.JacksonException;

/**
 * P45: listener ném lỗi → thử lại TẠI CHỖ (blocking retry) 2 lần, cách nhau 1 giây → tổng 3 lần.
 * Vẫn lỗi → DeadLetterPublishingRecoverer gửi message sang "<topic>-dlt" (tên mặc định của Spring Kafka 4, cùng số partition), kèm header
 * kafka_dlt-exception-*, kafka_dlt-original-topic/partition/offset/consumer-group, rồi commit offset để đi tiếp.
 * Không có DLT: một message hỏng ("poison pill") làm cả partition kẹt mãi, mọi message sau nó không được đọc.
 *
 * Boot tự gắn bean CommonErrorHandler này vào container factory mặc định → áp cho MỌI @KafkaListener.
 */
@Configuration(proxyBeanMethods = false)
class KafkaErrorHandlingConfig {

    private static final Logger log = LoggerFactory.getLogger(KafkaErrorHandlingConfig.class);

    static final long RETRY_INTERVAL_MS = 1_000;
    /** 1 lần đầu + 2 lần thử lại = 3 lần. */
    static final long MAX_RETRIES = 2;

    /** Tên mặc định của DeadLetterPublishingRecoverer: "<topic>-dlt", CÙNG số partition với message gốc → DLT cần ≥ 3 partition. */
    @Bean
    NewTopic orderEventsDeadLetterTopic() {
        return TopicBuilder.name("order.events-dlt").partitions(3).replicas(1).build();
    }

    @Bean
    DefaultErrorHandler kafkaErrorHandler(KafkaTemplate<String, String> kafka) {
        DeadLetterPublishingRecoverer toDeadLetter = new DeadLetterPublishingRecoverer(kafka);
        DefaultErrorHandler handler =
                new DefaultErrorHandler(toDeadLetter, new FixedBackOff(RETRY_INTERVAL_MS, MAX_RETRIES));
        // Lỗi "vĩnh viễn": JSON hỏng hoặc thiếu dữ liệu, thử bao nhiêu lần cũng vậy → vào DLT ngay, không tốn 2 giây
        // retry
        handler.addNotRetryableExceptions(JacksonException.class, InvalidEventException.class);
        handler.setRetryListeners((record, error, attempt) -> log.warn(
                "Lần {} xử lý thất bại: {}-{} offset {} (key {}): {}",
                attempt,
                record.topic(),
                record.partition(),
                record.offset(),
                record.key(),
                NestedExceptionUtils.getMostSpecificCause(error).toString()));
        return handler;
    }
}
