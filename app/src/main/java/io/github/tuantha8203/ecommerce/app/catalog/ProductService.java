package io.github.tuantha8203.ecommerce.app.catalog;

import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProductService {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;

    public ProductService(ProductRepository productRepository, CategoryRepository categoryRepository) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
    }

    public List<Product> findAll() {
        return productRepository.findAll(Sort.by("id"));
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