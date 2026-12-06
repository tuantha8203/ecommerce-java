package io.github.tuantha8203.ecommerce.app.catalog;

import java.util.List;
import java.util.Optional;

public interface ProductRepository {

    List<Product> findAll();

    Optional<Product> findById(Long id);

    /**
     * id == null thì cấp id mới, ngược lại ghi đè sản phẩm có id đó.
     */
    Product save(Product product);

    /**
     * true nếu có sản phẩm để xoá.
     */
    boolean deleteById(Long id);
}