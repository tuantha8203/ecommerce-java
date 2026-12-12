package io.github.tuantha8203.ecommerce.app.order.adapter.out.messaging;

import io.github.tuantha8203.ecommerce.app.order.event.OrderCreated;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import tools.jackson.databind.json.JsonMapper;

/**
 * P44: đẩy OrderCreated lên topic order.events SAU KHI transaction commit (đơn bị rollback thì không phát sự kiện).
 * Key = orderId: Kafka băm key để chọn partition → mọi sự kiện của CÙNG một đơn (Created, Paid, Cancelled…)
 * vào cùng một partition và được đọc đúng thứ tự.
 * Gửi lỗi (Kafka sập…) thì CHỈ log: đơn đã commit, không được làm request thất bại sau khi dữ liệu đã lưu.
 * Cái giá: sự kiện có thể MẤT (dual write: DB và Kafka không cùng transaction) → P46 sửa bằng Transactional Outbox.
 */
@Component
class OrderEventsKafkaPublisher {

    private static final Logger log = LoggerFactory.getLogger(OrderEventsKafkaPublisher.class);

    private final KafkaTemplate<String, String> kafka;
    private final JsonMapper json;

    OrderEventsKafkaPublisher(KafkaTemplate<String, String> kafka, JsonMapper json) {
        this.kafka = kafka;
        this.json = json;
    }

    @TransactionalEventListener
    void on(OrderCreated event) {
        OrderCreatedMessage message = OrderCreatedMessage.from(event);
        String key = String.valueOf(event.orderId());
        try {
            kafka.send(OrderEventsTopicConfig.ORDER_EVENTS, key, json.writeValueAsString(message))
                    .whenComplete((result, error) -> {
                        if (error != null) {
                            // toString(): không truyền Throwable làm tham số cuối, tránh in cả stack trace (bài học
                            // P41)
                            log.error(
                                    "Không gửi được {} của đơn #{} lên Kafka: {}",
                                    OrderCreatedMessage.TYPE,
                                    event.orderId(),
                                    error.toString());
                            return;
                        }
                        RecordMetadata sent = result.getRecordMetadata();
                        log.info(
                                "Đã gửi {} của đơn #{} → {} partition {} offset {}",
                                OrderCreatedMessage.TYPE,
                                event.orderId(),
                                sent.topic(),
                                sent.partition(),
                                sent.offset());
                    });
        } catch (RuntimeException e) {
            // send() có thể ném ngay (vd. chờ metadata của broker quá max.block.ms) chứ không qua future
            log.error(
                    "Không gửi được {} của đơn #{} lên Kafka: {}",
                    OrderCreatedMessage.TYPE,
                    event.orderId(),
                    e.toString());
        }
    }
}
