package io.github.tuantha8203.ecommerce.app.inventory;

public class InsufficientStockException extends RuntimeException {

    private final Long productId;
    private final int requested;
    private final int available;

    public InsufficientStockException(Long productId, int requested, int available) {
        super("Sản phẩm id = %d chỉ còn %d, không đủ %d".formatted(productId, available, requested));
        this.productId = productId;
        this.requested = requested;
        this.available = available;
    }

    public Long productId() {
        return productId;
    }

    public int requested() {
        return requested;
    }

    public int available() {
        return available;
    }
}
