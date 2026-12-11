package io.github.tuantha8203.ecommerce.app.catalog;

import io.github.tuantha8203.ecommerce.app.catalog.mongo.CategoryDocumentRepository;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.CategoryRef;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.MongoSequenceGenerator;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.ProductDocument;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.ProductDocumentRepository;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.SearchText;
import java.time.Clock;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * Không có @Transactional: mỗi thao tác ghi đúng MỘT document, và ghi một document trong MongoDB là nguyên tử.
 * Chi tiết sản phẩm được cache trong Redis (P24): đọc qua getDetails, ghi xong thì xoá cache.
 */
@Service
public class ProductService {

    private final ProductDocumentRepository products;
    private final CategoryDocumentRepository categories;
    private final ProductSearchRepository searchRepository;
    private final ProductFacetsRepository facetsRepository;
    private final ProductTextSearchRepository textSearchRepository;
    private final MongoSequenceGenerator sequences;
    private final Clock clock;
    private final ProductCache cache;

    public ProductService(
            ProductDocumentRepository products,
            CategoryDocumentRepository categories,
            ProductSearchRepository searchRepository,
            ProductFacetsRepository facetsRepository,
            ProductTextSearchRepository textSearchRepository,
            MongoSequenceGenerator sequences,
            Clock clock,
            ProductCache cache) {
        this.products = products;
        this.categories = categories;
        this.searchRepository = searchRepository;
        this.facetsRepository = facetsRepository;
        this.textSearchRepository = textSearchRepository;
        this.sequences = sequences;
        this.clock = clock;
        this.cache = cache;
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

    public ProductFacets facets(ProductFacetsQuery query) {
        return facetsRepository.facets(query.filter());
    }

    /**
     * Chuẩn hoá từ khoá theo ĐÚNG cách đã chuẩn hoá dữ liệu, rồi mới tìm.
     */
    public ProductSearchResult search(ProductSearchQuery query) {
        String normalized = SearchText.normalize(query.q());
        return new ProductSearchResult(
                normalized, textSearchRepository.search(normalized, query.categoryId(), query.sizeOrDefault()));
    }

    /**
     * Cache-aside: thử Redis trước; miss thì đọc MongoDB rồi nạp vào cache.
     * Không cache "không tìm thấy": getById ném 404 trước khi tới bước put.
     */
    public ProductResponse getDetails(Long id) {
        return cache.get(id).orElseGet(() -> {
            ProductResponse fresh = ProductResponse.from(getById(id));
            cache.put(fresh);
            return fresh;
        });
    }

    /**
     * Luôn đọc MongoDB (không qua cache): dùng cho ghi và cho mọi chỗ cần dữ liệu mới nhất.
     */
    public ProductDocument getById(Long id) {
        return products.findById(id).orElseThrow(() -> new ProductNotFoundException(id));
    }

    /**
     * insert (không phải save): không bao giờ ghi đè document có sẵn. SKU trùng → DuplicateKeyException → 409.
     * Không cần xoá cache: id mới chưa từng được cache.
     */
    public ProductDocument create(ProductRequest request) {
        return products.insert(new ProductDocument(
                sequences.next("products"),
                request.sku(),
                request.name(),
                request.description(),
                request.price(),
                categoryRef(request.categoryId()),
                request.attributesOrEmpty(),
                clock.instant(),
                request.brand(),
                null));
    }

    /**
     * PUT thay thế toàn bộ những gì client gửi. rating và images KHÔNG do client gửi: phải mang từ bản hiện tại sang,
     * nếu không save() ghi đè cả document sẽ xoá mất điểm đánh giá và ảnh.
     * Ghi MongoDB TRƯỚC, xoá cache SAU: nếu ghi lỗi thì cache (vẫn khớp DB) được giữ nguyên.
     */
    public ProductDocument update(Long id, ProductRequest request) {
        ProductDocument current = getById(id);
        ProductDocument saved = products.save(new ProductDocument(
                id,
                request.sku(),
                request.name(),
                request.description(),
                request.price(),
                categoryRef(request.categoryId()),
                request.attributesOrEmpty(),
                current.createdAt(),
                request.brand(),
                current.rating(),
                null,
                current.images()));
        cache.evict(id);
        return saved;
    }

    public void delete(Long id) {
        products.delete(getById(id));
        cache.evict(id);
    }

    private CategoryRef categoryRef(Long categoryId) {
        return categories
                .findById(categoryId)
                .map(CategoryRef::of)
                .orElseThrow(() -> new CategoryNotFoundException(categoryId));
    }
}
