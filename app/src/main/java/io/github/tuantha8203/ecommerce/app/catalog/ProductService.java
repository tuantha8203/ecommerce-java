package io.github.tuantha8203.ecommerce.app.catalog;

import io.github.tuantha8203.ecommerce.app.catalog.mongo.CategoryDocumentRepository;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.CategoryRef;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.MongoSequenceGenerator;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.ProductDocument;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.ProductDocumentRepository;

import java.time.Clock;
import java.util.List;

import org.springframework.stereotype.Service;

/**
 * Không còn @Transactional: mỗi thao tác ghi đúng MỘT document, và ghi một document trong MongoDB là nguyên tử.
 * (@Transactional ở đây sẽ dùng transaction manager của JPA, không có tác dụng gì với Mongo.)
 */
@Service
public class ProductService {

    private final ProductDocumentRepository products;
    private final CategoryDocumentRepository categories;
    private final ProductSearchRepository searchRepository;
    private final MongoSequenceGenerator sequences;
    private final Clock clock;

    public ProductService(ProductDocumentRepository products, CategoryDocumentRepository categories, ProductSearchRepository searchRepository, MongoSequenceGenerator sequences, Clock clock) {
        this.products = products;
        this.categories = categories;
        this.searchRepository = searchRepository;
        this.sequences = sequences;
        this.clock = clock;
    }

    public ProductPage findPage(ProductPageQuery query) {
        int page = query.pageOrDefault();
        int size = query.sizeOrDefault();
        List<ProductDocument> items = searchRepository.findPage(query.filter(), page, size);
        long total = searchRepository.count(query.filter());
        return ProductPage.of(items, page, size, total);
    }

    public ProductSlice scroll(ProductScrollQuery query) {
        int size = query.sizeOrDefault();
        List<ProductDocument> rows = searchRepository.findAfter(query.filter(), query.after(), size + 1);
        boolean hasNext = rows.size() > size;
        List<ProductDocument> items = hasNext ? rows.subList(0, size) : rows;
        Long nextCursor = hasNext ? items.getLast().id() : null;
        return new ProductSlice(items.stream().map(ProductResponse::from).toList(), nextCursor);
    }

    public ProductDocument getById(Long id) {
        return products.findById(id).orElseThrow(() -> new ProductNotFoundException(id));
    }

    /**
     * insert (không phải save): không bao giờ ghi đè document có sẵn. SKU trùng → DuplicateKeyException → 409.
     */
    public ProductDocument create(ProductRequest request) {
        return products.insert(new ProductDocument(sequences.next("products"), request.sku(), request.name(), request.description(), request.price(), categoryRef(request.categoryId()), request.attributesOrEmpty(), clock.instant()));
    }

    /**
     * Document bất biến: tạo bản mới với cùng id rồi save = thay thế toàn bộ (đúng nghĩa PUT).
     */
    public ProductDocument update(Long id, ProductRequest request) {
        ProductDocument current = getById(id);
        return products.save(new ProductDocument(id, request.sku(), request.name(), request.description(), request.price(), categoryRef(request.categoryId()), request.attributesOrEmpty(), current.createdAt()));
    }

    public void delete(Long id) {
        products.delete(getById(id));
    }

    private CategoryRef categoryRef(Long categoryId) {
        return categories.findById(categoryId).map(CategoryRef::of).orElseThrow(() -> new CategoryNotFoundException(categoryId));
    }
}