package io.github.tuantha8203.ecommerce.app.catalog.mongo;

import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface CategoryDocumentRepository extends MongoRepository<CategoryDocument, Long> {

    Optional<CategoryDocument> findBySlug(String slug);
}
