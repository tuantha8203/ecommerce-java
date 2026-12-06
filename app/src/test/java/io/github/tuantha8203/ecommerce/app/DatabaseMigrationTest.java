package io.github.tuantha8203.ecommerce.app;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.tuantha8203.ecommerce.app.catalog.Category;
import io.github.tuantha8203.ecommerce.app.catalog.CategoryRepository;
import io.github.tuantha8203.ecommerce.app.catalog.Product;
import io.github.tuantha8203.ecommerce.app.catalog.ProductRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
@DisplayName("Database migration")
class DatabaseMigrationTest {

    @Autowired
    Flyway flyway;

    @Autowired
    CategoryRepository categoryRepository;

    @Autowired
    ProductRepository productRepository;

    @Test
    @DisplayName("mọi migration đã được áp dụng, không còn migration chờ")
    void noPendingMigrations() {
        assertThat(flyway.info().applied()).isNotEmpty();
        assertThat(flyway.info().pending()).isEmpty();
    }

    @Test
    @DisplayName("V2 đã seed 3 danh mục gốc")
    void referenceCategoriesAreSeeded() {
        assertThat(List.of("ao", "quan", "phu-kien")).allSatisfy(slug -> assertThat(categoryRepository.findBySlug(slug)).isPresent());
    }

    @Test
    @DisplayName("check constraint chặn giá <= 0 ngay tại database, kể cả khi bỏ qua validation")
    void databaseRejectsNonPositivePrice() {
        Category category = categoryRepository.findBySlug("ao").orElseThrow();
        String sku = "DB-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        Product product = new Product(sku, "Gia sai", null, BigDecimal.ZERO, category);

        assertThatThrownBy(() -> productRepository.saveAndFlush(product)).isInstanceOf(DataIntegrityViolationException.class);
    }
}