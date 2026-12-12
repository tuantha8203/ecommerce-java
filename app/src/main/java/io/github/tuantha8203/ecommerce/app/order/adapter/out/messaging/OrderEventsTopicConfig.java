package io.github.tuantha8203.ecommerce.app.order.adapter.out.messaging;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

/**
 * P44: topic order.events. KafkaAdmin của Boot tạo topic lúc khởi động nếu chưa có (broker đã tắt auto-create).
 * 3 partition: tối đa 3 consumer CÙNG một group đọc song song; thứ tự chỉ được đảm bảo TRONG một partition.
 * replicas(1) vì môi trường dev chỉ có 1 broker; production thường là 3 (chịu được 1 broker chết).
 */
@Configuration(proxyBeanMethods = false)
class OrderEventsTopicConfig {

    static final String ORDER_EVENTS = "order.events";

    @Bean
    NewTopic orderEventsTopic() {
        return TopicBuilder.name(ORDER_EVENTS).partitions(3).replicas(1).build();
    }
}
