package io.github.tuantha8203.ecommerce.app.catalog;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;

@Service
public class ProductService {

    private final ProductRepository productRepository;

    public ProductService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    public List<Product> findAll() {
        return productRepository.findAll();
    }

    public Optional<Product> findById(Long id) {
        return productRepository.findById(id);
    }

    public Product create(ProductRequest request) {
        return productRepository.save(toProduct(null, request));
    }

    /**
     * PUT = thay thế toàn bộ. Không tồn tại thì trả Optional.empty(), không tự tạo mới.
     */
    public Optional<Product> update(Long id, ProductRequest request) {
        return productRepository.findById(id).map(existing -> productRepository.save(toProduct(id, request)));
    }

    public boolean delete(Long id) {
        return productRepository.deleteById(id);
    }

    private static Product toProduct(Long id, ProductRequest request) {
        return new Product(id, request.sku(), request.name(), request.description(), request.price());
    }
}