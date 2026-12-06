package io.github.tuantha8203.ecommerce.app.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.persistence.EntityManager;

import java.math.BigDecimal;
import java.util.UUID;

import org.hibernate.Hibernate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
@DisplayName("Persistence context")
class PersistenceContextTest {

    @Autowired
    EntityManager entityManager;

    @Autowired
    ProductRepository productRepository;

    @Autowired
    CategoryRepository categoryRepository;

    Long productId;

    @BeforeEach
    void createProduct() {
        String suffix = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        Category category = categoryRepository.save(new Category("pc-" + suffix.toLowerCase(), "PC test"));
        Product product = productRepository.save(new Product("PC-" + suffix, "Ao thun", null, new BigDecimal("150000"), category));
        productId = product.getId();

        entityManager.flush(); // ghi mọi thay đổi đang chờ xuống database
        entityManager.clear(); // xoá persistence context: lần đọc sau buộc phải SELECT lại
    }

    @Test
    @DisplayName("đọc 2 lần cùng id → cùng một object, chỉ 1 câu SELECT (cache cấp 1)")
    void sameInstanceWithinPersistenceContext() {
        Product first = entityManager.find(Product.class, productId);
        Product second = entityManager.find(Product.class, productId);

        assertThat(second).isSameAs(first);
    }

    @Test
    @DisplayName("sửa entity đang được quản lý → tự UPDATE khi flush, không cần save()")
    void dirtyCheckingWritesChangesWithoutSave() {
        Product product = entityManager.find(Product.class, productId);
        product.replaceWith(product.getSku(), product.getName(), product.getDescription(), new BigDecimal("199000"), product.getCategory());

        entityManager.flush();
        entityManager.clear();

        assertThat(entityManager.find(Product.class, productId).getPrice()).isEqualByComparingTo("199000");
    }

    @Test
    @DisplayName("category LAZY: lấy id không nạp, đọc name mới SELECT categories")
    void categoryIsLoadedLazily() {
        Product product = entityManager.find(Product.class, productId);

        assertThat(Hibernate.isInitialized(product.getCategory())).isFalse();
        assertThat(product.getCategory().getId()).isNotNull();
        assertThat(Hibernate.isInitialized(product.getCategory())).isFalse();

        product.getCategory().getName();

        assertThat(Hibernate.isInitialized(product.getCategory())).isTrue();
    }
}