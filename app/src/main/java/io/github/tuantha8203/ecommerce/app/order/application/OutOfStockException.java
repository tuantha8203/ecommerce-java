package io.github.tuantha8203.ecommerce.app.order.application;

public class OutOfStockException extends RuntimeException {

    public OutOfStockException(Long productId, int requested, int available) {
        super("Sản phẩm id = %d chỉ còn %d, không đủ %d".formatted(productId, available, requested));
    }
}
