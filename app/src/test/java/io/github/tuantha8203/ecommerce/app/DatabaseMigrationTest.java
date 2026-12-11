package io.github.tuantha8203.ecommerce.app;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;

@IntegrationTest
@DisplayName("Database migration")
class DatabaseMigrationTest {

    @Autowired
    Flyway flyway;

    @Autowired
    JdbcClient jdbc;

    @Test
    @DisplayName("mọi migration đã được áp dụng, không còn migration chờ")
    void noPendingMigrations() {
        assertThat(flyway.info().applied()).isNotEmpty();
        assertThat(flyway.info().pending()).isEmpty();
    }

    @Test
    @DisplayName("V7: bảng catalog đã rời PostgreSQL (ADR-002)")
    void catalogTablesAreGone() {
        assertThat(jdbc.sql("select to_regclass('products') is null and to_regclass('categories') is null")
                        .query(Boolean.class)
                        .single())
                .isTrue();
    }

    @Test
    @DisplayName("check constraint chặn tổng tiền âm ngay tại database, kể cả khi bỏ qua tầng ứng dụng")
    void databaseRejectsNegativeOrderTotal() {
        assertThatThrownBy(() -> jdbc.sql(
                                "insert into orders (customer_email, total_amount) values ('ck@example.com', -1)")
                        .update())
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
