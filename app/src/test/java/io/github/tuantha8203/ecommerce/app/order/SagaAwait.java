package io.github.tuantha8203.ecommerce.app.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import org.springframework.jdbc.core.simple.JdbcClient;

/** P47: đặt đơn giờ chỉ MỞ saga; test phải chờ inventory trả lời trước khi pay/ship/cancel hay kiểm tra tồn kho. */
public final class SagaAwait {

    static final Duration TIMEOUT = Duration.ofSeconds(30);

    private SagaAwait() {}

    public static void awaitSagaState(JdbcClient jdbc, Long orderId, String expected) {
        await().atMost(TIMEOUT)
                .untilAsserted(() -> assertThat(jdbc.sql("select state from checkout_saga where order_id = :id")
                                .param("id", orderId)
                                .query(String.class)
                                .optional())
                        .as("trạng thái saga của đơn %d", orderId)
                        .contains(expected));
    }

    public static void awaitStockReserved(JdbcClient jdbc, Long orderId) {
        awaitSagaState(jdbc, orderId, "STOCK_RESERVED");
    }
}
