package io.github.tuantha8203.ecommerce.app.catalog.mongo;

import org.springframework.data.mongodb.repository.MongoRepository;

public interface ReviewDocumentRepository extends MongoRepository<ReviewDocument, Long> {
}