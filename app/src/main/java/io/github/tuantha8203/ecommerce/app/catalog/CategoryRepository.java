package io.github.tuantha8203.ecommerce.app.catalog;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoryRepository extends JpaRepository<Category, Long> {

    /**
     * Spring Data tự sinh câu query từ tên method: select … from categories where slug = ?
     */
    Optional<Category> findBySlug(String slug);
}