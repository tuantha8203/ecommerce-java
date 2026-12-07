package io.github.tuantha8203.ecommerce.app.catalog.mongo;

import java.util.Optional;

import org.springframework.data.mongodb.repository.MongoRepository;

public interface ProductDocumentRepository extends MongoRepository<ProductDocument, Long> {

    Optional<ProductDocument> findBySku(String sku);
}