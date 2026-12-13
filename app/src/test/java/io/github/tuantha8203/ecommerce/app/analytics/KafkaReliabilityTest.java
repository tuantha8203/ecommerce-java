package io.github.tuantha8203.ecommerce.app.analytics;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import io.github.tuantha8203.ecommerce.app.IntegrationTest;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.Header;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

/**
 * P45 DoD: message lỗi vào DLT sau 3 lần; message trùng không xử lý 2 lần.
 * Message gửi THẲNG lên order.events bằng KafkaTemplate (như một producer bất kỳ), không đi qua đặt hàng.
 * @MockitoSpyBean: recorder thật, chỉ giả lỗi cho đơn được chọn → context riêng (có Kafka/Postgres riêng).
 */
@IntegrationTest
@DisplayName("Kafka: retry, Dead Letter Topic, consumer idempotent")
class KafkaReliabilityTest {

    private static final String TOPIC = "order.events";
    private static final String DLT = "order.events-dlt";

    @Autowired
    KafkaTemplate<String, String> kafka;

    @Autowired
    ConsumerFactory<String, String> consumerFactory;

    @Autowired
    JdbcTemplate jdbc;

    @MockitoSpyBean
    OrderAnalyticsRecorder recorder;

    @Test
    @DisplayName("lỗi tạm thời (database): thử đúng 3 lần rồi vào DLT, header ghi group và lỗi gốc")
    void transientFailureIsRetriedThreeTimesThenDeadLettered() throws Exception {
        long orderId = newOrderId();
        doThrow(new DataAccessResourceFailureException("database tạm thời không truy cập được"))
                .when(recorder)
                .record(argThat(event -> event != null && Long.valueOf(orderId).equals(event.orderId())));

        send(orderId, message(UUID.randomUUID(), orderId));

        ConsumerRecord<String, String> dead = recordsWithKey(DLT, String.valueOf(orderId), 1, Duration.ofSeconds(20))
                .getFirst();
        assertThat(header(dead, KafkaHeaders.DLT_ORIGINAL_TOPIC)).isEqualTo(TOPIC);
        assertThat(header(dead, KafkaHeaders.DLT_ORIGINAL_CONSUMER_GROUP)).isEqualTo(OrderAnalyticsService.GROUP);
        assertThat(header(dead, KafkaHeaders.DLT_EXCEPTION_STACKTRACE))
                .contains("DataAccessResourceFailureException")
                .contains("database tạm thời không truy cập được");
        // 1 lần đầu + 2 lần retry; mỗi lần lỗi đều rollback, không để lại dòng nào
        verify(recorder, times(3))
                .record(argThat(event -> event != null && Long.valueOf(orderId).equals(event.orderId())));
        assertThat(analyticsRowsForOrder(orderId)).isZero();
    }

    @Test
    @DisplayName("JSON hỏng: mỗi group đưa vào DLT một bản, không retry")
    void malformedJsonGoesToDeadLetterTopicForEachGroup() throws Exception {
        long orderId = newOrderId();

        send(orderId, "đây không phải JSON");

        // P49: thêm group order-history (read model CQRS) – cũng phải đưa message hỏng vào DLT
        List<ConsumerRecord<String, String>> dead =
                recordsWithKey(DLT, String.valueOf(orderId), 3, Duration.ofSeconds(20));
        assertThat(dead.stream()
                        .map(record -> header(record, KafkaHeaders.DLT_ORIGINAL_CONSUMER_GROUP))
                        .collect(Collectors.toSet()))
                .containsExactlyInAnyOrder("notification", "analytics", "order-history");
    }

    @Test
    @DisplayName("thiếu eventId: InvalidEventException, vào DLT")
    void messageWithoutEventIdGoesToDeadLetterTopic() throws Exception {
        long orderId = newOrderId();
        String withoutEventId = """
                {"type":"OrderCreated","orderId":%d,"total":180000,"currency":"VND","occurredAt":"2026-12-12T03:00:00Z"}
                """.formatted(orderId).strip();

        send(orderId, withoutEventId);

        // P49: 3 group (notification, analytics, order-history) đều từ chối message thiếu eventId
        List<ConsumerRecord<String, String>> dead =
                recordsWithKey(DLT, String.valueOf(orderId), 3, Duration.ofSeconds(20));
        // hasSize trước: allSatisfy trên danh sách RỖNG luôn đúng (test đã pass dù DLT không nhận gì)
        assertThat(dead)
                .hasSize(3)
                .allSatisfy(record -> assertThat(header(record, KafkaHeaders.DLT_EXCEPTION_STACKTRACE))
                        .contains("InvalidEventException"));
    }

    @Test
    @DisplayName("message trùng (cùng eventId) chỉ được xử lý MỘT lần ở mỗi group")
    void duplicateMessageIsProcessedOnlyOnce() throws Exception {
        long orderId = newOrderId();
        UUID duplicated = UUID.randomUUID();
        UUID marker = UUID.randomUUID();

        send(orderId, message(duplicated, orderId));
        send(orderId, message(duplicated, orderId)); // gửi lại y hệt: như producer retry hoặc relay gửi lặp
        send(orderId, message(marker, orderId)); // cùng key → cùng partition → được đọc SAU hai bản trên

        // Marker đã được ghi ở cả hai group ⇒ hai bản trùng đứng trước nó trong partition chắc chắn đã xử lý xong
        await().atMost(Duration.ofSeconds(20))
                .untilAsserted(() -> assertThat(processedRows(marker)).isEqualTo(2));

        assertThat(analyticsRowsForEvent(duplicated)).isEqualTo(1);
        assertThat(processedRows(duplicated)).isEqualTo(2); // một dòng cho notification, một cho analytics
        verify(recorder, times(1)).record(argThat(event -> event != null && duplicated.equals(event.eventId())));
    }

    private void send(long key, String value) throws Exception {
        kafka.send(TOPIC, String.valueOf(key), value).get(5, TimeUnit.SECONDS);
    }

    private static String message(UUID eventId, long orderId) {
        return """
                {"eventId":"%s","type":"OrderCreated","orderId":%d,"total":180000,"currency":"VND","occurredAt":"2026-12-12T03:00:00Z"}
                """.formatted(eventId, orderId).strip();
    }

    private static long newOrderId() {
        return ThreadLocalRandom.current().nextLong(8_000_000_000L, 8_999_999_999L);
    }

    private int analyticsRowsForOrder(long orderId) {
        return jdbc.queryForObject("SELECT count(*) FROM order_analytics WHERE order_id = ?", Integer.class, orderId);
    }

    private int analyticsRowsForEvent(UUID eventId) {
        return jdbc.queryForObject("SELECT count(*) FROM order_analytics WHERE event_id = ?", Integer.class, eventId);
    }

    private int processedRows(UUID eventId) {
        return jdbc.queryForObject("SELECT count(*) FROM processed_events WHERE event_id = ?", Integer.class, eventId);
    }

    private static String header(ConsumerRecord<String, String> record, String name) {
        Header header = record.headers().lastHeader(name);
        return header == null ? null : new String(header.value(), StandardCharsets.UTF_8);
    }

    /** Đọc topic từ đầu bằng group ngẫu nhiên; dừng khi đủ `expected` message có key cho trước hoặc hết giờ. */
    private List<ConsumerRecord<String, String>> recordsWithKey(
            String topic, String key, int expected, Duration within) {
        List<ConsumerRecord<String, String>> found = new ArrayList<>();
        try (Consumer<String, String> consumer = consumerFactory.createConsumer("test-" + UUID.randomUUID(), null)) {
            consumer.subscribe(List.of(topic));
            long deadline = System.nanoTime() + within.toNanos();
            while (System.nanoTime() < deadline && found.size() < expected) {
                for (ConsumerRecord<String, String> record : consumer.poll(Duration.ofMillis(200))) {
                    if (key.equals(record.key())) {
                        found.add(record);
                    }
                }
            }
        }
        return found;
    }
}
