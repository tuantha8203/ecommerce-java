package io.github.tuantha8203.ecommerce.app;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.tuantha8203.ecommerce.app.catalog.Category;
import io.github.tuantha8203.ecommerce.app.catalog.CategoryRepository;
import io.github.tuantha8203.ecommerce.app.catalog.Product;
import io.github.tuantha8203.ecommerce.app.catalog.ProductRepository;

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
 * Transaction A đọc giá 2 lần. Giữa 2 lần đọc, transaction B (REQUIRES_NEW, connection khác) sửa giá và commit.
 * Không cần thread: REQUIRES_NEW tạm dừng A, chạy B đến khi commit, rồi quay lại A.
 */
@IntegrationTest
@DisplayName("Isolation level")
class TransactionIsolationTest {

    @Autowired
    PlatformTransactionManager transactionManager;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    ProductRepository productRepository;

    @Autowired
    CategoryRepository categoryRepository;

    Long productId;

    @BeforeEach
    void createProduct() {
        String suffix = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        Category category = categoryRepository.findBySlug("ao").orElseThrow();
        productId = productRepository.save(new Product("ISO-" + suffix, "Ao test", null, new BigDecimal("100000"), category)).getId();
    }

    @AfterEach
    void cleanUp() {
        jdbc.sql("delete from products where id = :id").param("id", productId).update();
    }

    @Test
    @DisplayName("READ_COMMITTED: lần đọc thứ 2 thấy thay đổi B vừa commit (non-repeatable read)")
    void readCommittedSeesCommittedChanges() {
        List<BigDecimal> prices = readTwiceWhileAnotherTransactionUpdates(TransactionDefinition.ISOLATION_READ_COMMITTED);

        assertThat(prices.get(0)).isEqualByComparingTo("100000");
        assertThat(prices.get(1)).isEqualByComparingTo("120000");
    }

    @Test
    @DisplayName("REPEATABLE_READ: cả 2 lần đọc cùng một snapshot, không thấy thay đổi của B")
    void repeatableReadKeepsSnapshot() {
        List<BigDecimal> prices = readTwiceWhileAnotherTransactionUpdates(TransactionDefinition.ISOLATION_REPEATABLE_READ);

        assertThat(prices.get(0)).isEqualByComparingTo("100000");
        assertThat(prices.get(1)).isEqualByComparingTo("100000");
    }

    private List<BigDecimal> readTwiceWhileAnotherTransactionUpdates(int isolationLevel) {
        TransactionTemplate transactionA = new TransactionTemplate(transactionManager);
        transactionA.setIsolationLevel(isolationLevel);

        TransactionTemplate transactionB = new TransactionTemplate(transactionManager);
        transactionB.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        return transactionA.execute(status -> {
            BigDecimal first = readPrice();
            transactionB.executeWithoutResult(s -> jdbc.sql("update products set price = 120000 where id = :id").param("id", productId).update());
            BigDecimal second = readPrice();
            return List.of(first, second);
        });
    }

    private BigDecimal readPrice() {
        return jdbc.sql("select price from products where id = :id").param("id", productId).query(BigDecimal.class).single();
    }
}