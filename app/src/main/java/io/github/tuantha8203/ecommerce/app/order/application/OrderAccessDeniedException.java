package io.github.tuantha8203.ecommerce.app.order.application;

public class OrderAccessDeniedException extends RuntimeException {

    public OrderAccessDeniedException(String message) {
        super(message);
    }
}
