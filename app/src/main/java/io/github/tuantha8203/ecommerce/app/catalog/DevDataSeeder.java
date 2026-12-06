package io.github.tuantha8203.ecommerce.app.catalog;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Tạo sẵn vài danh mục cho môi trường dev. P12 sẽ thay bằng migration của Flyway.
 */
@Component
@Profile("!prod")
class DevDataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DevDataSeeder.class);

    private final CategoryRepository categoryRepository;

    DevDataSeeder(CategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    @Override
    public void run(String... args) {
        seed("ao", "Áo");
        seed("quan", "Quần");
        seed("phu-kien", "Phụ kiện");
    }

    private void seed(String slug, String name) {
        if (categoryRepository.findBySlug(slug).isEmpty()) {
            Category saved = categoryRepository.save(new Category(slug, name));
            log.info("Seed danh mục '{}' (id = {})", slug, saved.getId());
        }
    }
}