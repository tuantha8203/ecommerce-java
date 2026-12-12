package io.github.tuantha8203.ecommerce.app.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import io.github.tuantha8203.ecommerce.app.IntegrationTest;
import io.github.tuantha8203.ecommerce.app.order.event.OrderCreated;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.OffsetAndMetadata;
import org.apache.kafka.common.TopicPartition;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * P44 DoD: OrderCreated được 2 consumer group (notification, analytics) nhận độc lập.
 * Kiểm bằng OFFSET ĐÃ COMMIT của từng group trên đúng partition chứa message, không đếm metric:
 * test khác trong cùng context cũng tạo đơn và đẩy metric lên.
 */
@IntegrationTest
@DisplayName("Sự kiện đơn hàng trên Kafka")
class OrderEventsKafkaTest {

    private static final String TOPIC = "order.events";

    @Autowired
    TransactionTemplate transaction;

    @Autowired
    ApplicationEventPublisher events;

    @Autowired
    ConsumerFactory<String, String> consumerFactory;

    @Autowired
    KafkaAdmin kafkaAdmin;

    @Test
    @DisplayName("một OrderCreated tới CẢ HAI group notification và analytics; message không chứa email")
    void orderCreatedReachesBothConsumerGroups() {
        long orderId = newOrderId();

        publishInCommittedTransaction(orderId);

        ConsumerRecord<String, String> record = recordsWithKey(String.valueOf(orderId), 1, Duration.ofSeconds(10))
                .getFirst();
        assertThat(record.value())
                .contains("\"type\":\"OrderCreated\"")
                .contains("\"orderId\":" + orderId)
                .doesNotContain("khach@example.com");

        TopicPartition partition = new TopicPartition(record.topic(), record.partition());
        // Offset đã commit = vị trí message TIẾP THEO group sẽ đọc: lớn hơn offset của message nghĩa là đã đọc xong nó
        await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> {
            assertThat(committedOffset("notification", partition)).isGreaterThan(record.offset());
            assertThat(committedOffset("analytics", partition)).isGreaterThan(record.offset());
        });
    }

    @Test
    @DisplayName("các sự kiện của CÙNG một đơn (cùng key) vào cùng một partition")
    void eventsOfTheSameOrderGoToTheSamePartition() {
        long orderId = newOrderId();

        publishInCommittedTransaction(orderId);
        publishInCommittedTransaction(orderId);

        List<ConsumerRecord<String, String>> records =
                recordsWithKey(String.valueOf(orderId), 2, Duration.ofSeconds(10));
        assertThat(records).hasSize(2);
        assertThat(records.get(0).partition()).isEqualTo(records.get(1).partition());
        assertThat(records.get(0).offset()).isLessThan(records.get(1).offset()); // đúng thứ tự gửi
    }

    @Test
    @DisplayName("đơn bị rollback thì không có message nào lên Kafka")
    void rolledBackOrderPublishesNothing() {
        long orderId = newOrderId();

        transaction.executeWithoutResult(status -> {
            events.publishEvent(orderCreated(orderId));
            status.setRollbackOnly();
        });

        assertThat(recordsWithKey(String.valueOf(orderId), 0, Duration.ofSeconds(3)))
                .isEmpty();
    }

    private void publishInCommittedTransaction(long orderId) {
        // @TransactionalEventListener chỉ chạy khi sự kiện được phát TRONG transaction và transaction commit
        transaction.executeWithoutResult(status -> events.publishEvent(orderCreated(orderId)));
    }

    private static OrderCreated orderCreated(long orderId) {
        return new OrderCreated(orderId, "khach@example.com", new BigDecimal("180000"), "VND", Instant.now());
    }

    /** Id lớn, ngẫu nhiên: không đụng đơn mà test khác tạo trong cùng topic. */
    private static long newOrderId() {
        return ThreadLocalRandom.current().nextLong(9_000_000_000L, 9_999_999_999L);
    }

    /**
     * Đọc topic từ đầu bằng một group NGẪU NHIÊN (không ảnh hưởng offset của notification/analytics),
     * dừng khi tìm đủ `expected` message có key cho trước hoặc hết thời gian.
     */
    private List<ConsumerRecord<String, String>> recordsWithKey(String key, int expected, Duration within) {
        List<ConsumerRecord<String, String>> found = new ArrayList<>();
        try (Consumer<String, String> consumer = consumerFactory.createConsumer("test-" + UUID.randomUUID(), null)) {
            consumer.subscribe(List.of(TOPIC));
            long deadline = System.nanoTime() + within.toNanos();
            while (System.nanoTime() < deadline && (expected == 0 || found.size() < expected)) {
                for (ConsumerRecord<String, String> record : consumer.poll(Duration.ofMillis(200))) {
                    if (key.equals(record.key())) {
                        found.add(record);
                    }
                }
            }
        }
        return found;
    }

    private long committedOffset(String group, TopicPartition partition) throws Exception {
        try (AdminClient admin = AdminClient.create(kafkaAdmin.getConfigurationProperties())) {
            OffsetAndMetadata committed = admin.listConsumerGroupOffsets(group)
                    .partitionsToOffsetAndMetadata()
                    .get(5, TimeUnit.SECONDS)
                    .get(partition);
            return committed == null ? -1 : committed.offset();
        }
    }
}
