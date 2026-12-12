package io.github.tuantha8203.ecommerce.app.order.adapter.out.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;
import static org.mockito.Mockito.doThrow;

import io.github.tuantha8203.ecommerce.app.IntegrationTest;
import io.github.tuantha8203.ecommerce.app.order.event.OrderCreated;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * P46 DoD: kill app giữa chừng không mất sự kiện.
 * Relay tự động bị hoãn 1 giờ trong context này: test tự gọi publishPending() để quan sát từng trạng thái.
 */
@IntegrationTest
@TestPropertySource(properties = "outbox.relay.initial-delay-ms=3600000")
@DisplayName("Transactional Outbox")
class OutboxTest {

    private static final String TOPIC = "order.events";

    @Autowired
    TransactionTemplate transaction;

    @Autowired
    ApplicationEventPublisher events;

    @Autowired
    OutboxRelay relay;

    @MockitoSpyBean
    OrderOutbox outbox;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    ConsumerFactory<String, String> consumerFactory;

    @Test
    @DisplayName("đơn commit: sự kiện nằm trong outbox, CHƯA lên Kafka cho tới khi relay chạy; relay gửi đúng eventId")
    void committedOrderEventWaitsInOutboxUntilRelayRuns() {
        long orderId = newOrderId();

        publishInCommittedTransaction(orderId);

        assertThat(pendingRows(orderId)).isEqualTo(1);
        assertThat(recordsWithKey(orderId, 0, Duration.ofSeconds(2))).isEmpty(); // chưa ai gửi

        relay.publishPending();

        assertThat(pendingRows(orderId)).isZero();
        List<ConsumerRecord<String, String>> sent = recordsWithKey(orderId, 1, Duration.ofSeconds(10));
        assertThat(sent).hasSize(1);
        assertThat(sent.getFirst().value()).contains(eventIdOf(orderId).toString());
    }

    @Test
    @DisplayName("đơn rollback: không có gì trong outbox")
    void rolledBackOrderLeavesNothingInOutbox() {
        long orderId = newOrderId();

        transaction.executeWithoutResult(status -> {
            events.publishEvent(orderCreated(orderId));
            status.setRollbackOnly();
        });

        Integer rows = jdbc.queryForObject(
                "SELECT count(*) FROM outbox WHERE aggregate_id = ?", Integer.class, String.valueOf(orderId));
        assertThat(rows).isZero();
    }

    @Test
    @DisplayName("app chết SAU khi gửi, TRƯỚC khi đánh dấu: lượt sau gửi lại cùng eventId, consumer chỉ xử lý một lần")
    void eventIsNeverLostWhenRelayDiesAfterSendingBeforeMarking() {
        long orderId = newOrderId();
        publishInCommittedTransaction(orderId);
        long rowId = jdbc.queryForObject(
                "SELECT id FROM outbox WHERE aggregate_id = ?", Long.class, String.valueOf(orderId));
        UUID eventId = eventIdOf(orderId);
        // Lần đầu đánh dấu dòng NÀY thì "app chết" (message đã lên Kafka); lần sau chạy thật
        doThrow(new IllegalStateException("app bị kill ngay sau khi gửi"))
                .doCallRealMethod()
                .when(outbox)
                .markPublished(rowId);

        assertThatThrownBy(() -> relay.publishPending()).hasMessageContaining("bị kill");
        assertThat(pendingRows(orderId)).isEqualTo(1); // chưa đánh dấu → vẫn chờ, KHÔNG mất

        relay.publishPending(); // "app khởi động lại", relay chạy lượt mới

        assertThat(pendingRows(orderId)).isZero();
        List<ConsumerRecord<String, String>> sent = recordsWithKey(orderId, 2, Duration.ofSeconds(10));
        assertThat(sent).hasSize(2); // gửi 2 lần: at-least-once
        assertThat(sent).allSatisfy(record -> assertThat(record.value()).contains(eventId.toString()));
        // Consumer idempotent (P45): 2 bản cùng eventId → analytics chỉ ghi 1 dòng
        await().atMost(Duration.ofSeconds(15))
                .untilAsserted(() -> assertThat(jdbc.queryForObject(
                                "SELECT count(*) FROM processed_events WHERE event_id = ?", Integer.class, eventId))
                        .isEqualTo(2));
        assertThat(jdbc.queryForObject(
                        "SELECT count(*) FROM order_analytics WHERE event_id = ?", Integer.class, eventId))
                .isEqualTo(1);
    }

    private void publishInCommittedTransaction(long orderId) {
        transaction.executeWithoutResult(status -> events.publishEvent(orderCreated(orderId)));
    }

    private static OrderCreated orderCreated(long orderId) {
        return new OrderCreated(orderId, "khach@example.com", new BigDecimal("180000"), "VND", Instant.now());
    }

    private static long newOrderId() {
        return ThreadLocalRandom.current().nextLong(7_000_000_000L, 7_999_999_999L);
    }

    private int pendingRows(long orderId) {
        return jdbc.queryForObject(
                "SELECT count(*) FROM outbox WHERE aggregate_id = ? AND published_at IS NULL",
                Integer.class,
                String.valueOf(orderId));
    }

    private UUID eventIdOf(long orderId) {
        return jdbc.queryForObject(
                "SELECT event_id FROM outbox WHERE aggregate_id = ?", UUID.class, String.valueOf(orderId));
    }

    /** Đọc order.events từ đầu bằng group ngẫu nhiên; dừng khi đủ `expected` message có key, hoặc hết giờ. */
    private List<ConsumerRecord<String, String>> recordsWithKey(long orderId, int expected, Duration within) {
        String key = String.valueOf(orderId);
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
}
