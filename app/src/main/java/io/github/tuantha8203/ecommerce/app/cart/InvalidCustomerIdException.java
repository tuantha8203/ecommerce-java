package io.github.tuantha8203.ecommerce.app.cart;

class InvalidCustomerIdException extends RuntimeException {

    InvalidCustomerIdException() {
        super("Header X-Customer-Id phải gồm 1–64 ký tự chữ, số hoặc . _ @ -");
    }
}