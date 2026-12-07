package io.github.tuantha8203.ecommerce.app.catalog;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProductService {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final ProductSearchRepository searchRepository;

    public ProductService(ProductRepository productRepository, CategoryRepository categoryRepository, ProductSearchRepository searchRepository) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.searchRepository = searchRepository;
    }

    /**
     * Offset: 2 câu query (dữ liệu + COUNT), cùng một transaction để hai con số nhất quán.
     */
    @Transactional(readOnly = true)
    public ProductPage findPage(ProductPageQuery query) {
        int page = query.pageOrDefault();
        int size = query.sizeOrDefault();
        List<Product> products = searchRepository.findPage(query.filter(), page, size);
        long total = searchRepository.count(query.filter());
        return ProductPage.of(products, page, size, total);
    }

    /**
     * Keyset: lấy size + 1 dòng. Có dòng thừa nghĩa là còn trang sau, không cần COUNT.
     */
    @Transactional(readOnly = true)
    public ProductSlice scroll(ProductScrollQuery query) {
        int size = query.sizeOrDefault();
        List<Product> rows = searchRepository.findAfter(query.filter(), query.after(), size + 1);
        boolean hasNext = rows.size() > size;
        List<Product> items = hasNext ? rows.subList(0, size) : rows;
        Long nextCursor = hasNext ? items.getLast().getId() : null;
        return new ProductSlice(items.stream().map(ProductResponse::from).toList(), nextCursor);
    }

    public Product getById(Long id) {
        return productRepository.findById(id).orElseThrow(() -> new ProductNotFoundException(id));
    }

    @Transactional
    public Product create(ProductRequest request) {
        Product product = new Product(request.sku(), request.name(), request.description(), request.price(), getCategory(request.categoryId()));
        return productRepository.save(product);
    }

    /**
     * Không gọi save(): product đang được persistence context quản lý, Hibernate tự UPDATE khi commit.
     */
    @Transactional
    public Product update(Long id, ProductRequest request) {
        Product product = getById(id);
        product.replaceWith(request.sku(), request.name(), request.description(), request.price(), getCategory(request.categoryId()));
        return product;
    }

    @Transactional
    public void delete(Long id) {
        productRepository.delete(getById(id));
    }

    private Category getCategory(Long id) {
        return categoryRepository.findById(id).orElseThrow(() -> new CategoryNotFoundException(id));
    }
}