package io.github.tuantha8203.ecommerce.app.inventory.internal;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

/**
 * P47: inventory sở hữu topic lệnh (vào) và topic trả lời (ra) của saga checkout. Key = orderId.
 * DLT cùng 3 partition: DeadLetterPublishingRecoverer mặc định ghi vào cùng số partition với bản gốc.
 */
@Configuration
class InventoryTopicsConfig {

    static final String INVENTORY_COMMANDS = "inventory.commands";
    static final String INVENTORY_EVENTS = "inventory.events";

    @Bean
    NewTopic inventoryCommandsTopic() {
        return TopicBuilder.name(INVENTORY_COMMANDS).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic inventoryCommandsDltTopic() {
        return TopicBuilder.name(INVENTORY_COMMANDS + "-dlt")
                .partitions(3)
                .replicas(1)
                .build();
    }

    @Bean
    NewTopic inventoryEventsTopic() {
        return TopicBuilder.name(INVENTORY_EVENTS).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic inventoryEventsDltTopic() {
        return TopicBuilder.name(INVENTORY_EVENTS + "-dlt")
                .partitions(3)
                .replicas(1)
                .build();
    }
}
