package io.github.tuantha8203.ecommerce.app.messaging;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import net.javacrumbs.shedlock.core.LockAssert;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * P46: đọc outbox và gửi lên Kafka (P47a: dùng chung cho mọi module). Gửi xong VÀ broker xác nhận rồi mới đánh dấu published_at.
 * App chết trước khi gửi → dòng vẫn chờ → lượt sau gửi. Chết sau khi gửi, trước khi đánh dấu → lượt sau GỬI LẠI
 * (cùng eventId) → consumer idempotent (P45) bỏ qua. Không bao giờ mất; có thể trùng (at-least-once).
 * ShedLock: nhiều instance thì mỗi lúc chỉ MỘT relay chạy → giữ thứ tự theo id (cũng là thứ tự theo đơn).
 */
@Component
class OutboxRelay {

    static final String LOCK_NAME = "outbox-relay";

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);

    private final Outbox outbox;
    private final KafkaTemplate<String, String> kafka;
    private final int batchSize;
    private final long sendTimeoutMs;

    OutboxRelay(
            Outbox outbox,
            KafkaTemplate<String, String> kafka,
            MeterRegistry meters,
            @Value("${outbox.relay.batch-size:100}") int batchSize,
            @Value("${outbox.relay.send-timeout-ms:5000}") long sendTimeoutMs) {
        this.outbox = outbox;
        this.kafka = kafka;
        this.batchSize = batchSize;
        this.sendTimeoutMs = sendTimeoutMs;
        // Số sự kiện đang chờ gửi. Tăng mãi = relay không gửi được (Kafka sập, relay chết…) → alert ở Phase 7
        Gauge.builder("outbox.pending", outbox, Outbox::countPending)
                .description("Số sự kiện trong outbox chưa được gửi lên Kafka")
                .register(meters);
    }

    @Scheduled(
            initialDelayString = "${outbox.relay.initial-delay-ms:1000}",
            fixedDelayString = "${outbox.relay.fixed-delay-ms:500}")
    @SchedulerLock(name = LOCK_NAME, lockAtMostFor = "${outbox.relay.lock-at-most-for:PT1M}")
    public void run() {
        LockAssert.assertLocked();
        int sent = publishPending();
        if (sent > 0) {
            log.info("[outbox] đã gửi {} sự kiện lên Kafka", sent);
        }
    }

    /**
     * Gửi lần lượt theo id. Dừng ở dòng lỗi ĐẦU TIÊN: bỏ qua nó mà gửi tiếp thì sự kiện sau của cùng đơn
     * có thể lên Kafka trước sự kiện trước → mất thứ tự.
     *
     * @return số sự kiện đã gửi và đánh dấu trong lượt này
     */
    int publishPending() {
        int sent = 0;
        for (OutboxEvent event : outbox.findPending(batchSize)) {
            try {
                kafka.send(event.topic(), event.aggregateId(), event.payload())
                        .get(sendTimeoutMs, TimeUnit.MILLISECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return sent;
            } catch (ExecutionException | TimeoutException | RuntimeException e) {
                log.warn(
                        "[outbox] chưa gửi được sự kiện #{} ({} của đơn {}), thử lại ở lượt sau: {}",
                        event.id(),
                        event.eventType(),
                        event.aggregateId(),
                        e.toString());
                return sent;
            }
            outbox.markPublished(event.id());
            sent++;
        }
        return sent;
    }
}
