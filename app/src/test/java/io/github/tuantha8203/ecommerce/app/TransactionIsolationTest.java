package io.github.tuantha8203.ecommerce.app;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Transaction A đọc tổng tiền 2 lần. Giữa 2 lần đọc, transaction B (REQUIRES_NEW, connection khác) sửa và commit.
 * Từ P18 dùng bảng orders vì catalog đã rời PostgreSQL.
 */
@IntegrationTest
@DisplayName("Isolation level")
class TransactionIsolationTest {

    @Autowired
    PlatformTransactionManager transactionManager;

    @Autowired
    JdbcClient jdbc;

    Long orderId;

    @BeforeEach
    void createOrder() {
        orderId = jdbc.sql("insert into orders (customer_email, total_amount) values (:email, 100000) returning id")
                .param("email", "iso-" + UUID.randomUUID() + "@example.com")
                .query(Long.class)
                .single();
    }

    @AfterEach
    void cleanUp() {
        jdbc.sql("delete from orders where id = :id").param("id", orderId).update();
    }

    @Test
    @DisplayName("READ_COMMITTED: lần đọc thứ 2 thấy thay đổi B vừa commit (non-repeatable read)")
    void readCommittedSeesCommittedChanges() {
        List<BigDecimal> totals =
                readTwiceWhileAnotherTransactionUpdates(TransactionDefinition.ISOLATION_READ_COMMITTED);

        assertThat(totals.get(0)).isEqualByComparingTo("100000");
        assertThat(totals.get(1)).isEqualByComparingTo("120000");
    }

    @Test
    @DisplayName("REPEATABLE_READ: cả 2 lần đọc cùng một snapshot, không thấy thay đổi của B")
    void repeatableReadKeepsSnapshot() {
        List<BigDecimal> totals =
                readTwiceWhileAnotherTransactionUpdates(TransactionDefinition.ISOLATION_REPEATABLE_READ);

        assertThat(totals.get(0)).isEqualByComparingTo("100000");
        assertThat(totals.get(1)).isEqualByComparingTo("100000");
    }

    private List<BigDecimal> readTwiceWhileAnotherTransactionUpdates(int isolationLevel) {
        TransactionTemplate transactionA = new TransactionTemplate(transactionManager);
        transactionA.setIsolationLevel(isolationLevel);

        TransactionTemplate transactionB = new TransactionTemplate(transactionManager);
        transactionB.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        return transactionA.execute(status -> {
            BigDecimal first = readTotal();
            transactionB.executeWithoutResult(s -> jdbc.sql("update orders set total_amount = 120000 where id = :id")
                    .param("id", orderId)
                    .update());
            BigDecimal second = readTotal();
            return List.of(first, second);
        });
    }

    private BigDecimal readTotal() {
        return jdbc.sql("select total_amount from orders where id = :id")
                .param("id", orderId)
                .query(BigDecimal.class)
                .single();
    }
}
