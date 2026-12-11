package io.github.tuantha8203.ecommerce.app.cart;

class CartLimitExceededException extends RuntimeException {

    CartLimitExceededException(String message) {
        super(message);
    }
}
