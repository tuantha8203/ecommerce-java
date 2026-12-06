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

    public Product create(ProductRequest request) {
        return productRepository.save(toProduct(null, request));
    }

    private static Product toProduct(Long id, ProductRequest request) {
        return new Product(id, request.sku(), request.name(), request.description(), request.price());
    }

    public Product getById(Long id) {
        return productRepository.findById(id).orElseThrow(() -> new ProductNotFoundException(id));
    }

    /**
     * PUT = thay thế toàn bộ. Không tồn tại thì ném ProductNotFoundException, không tự tạo mới.
     */
    public Product update(Long id, ProductRequest request) {
        getById(id);
        return productRepository.save(toProduct(id, request));
    }

    public void delete(Long id) {
        if (!productRepository.deleteById(id)) {
            throw new ProductNotFoundException(id);
        }
    }
}