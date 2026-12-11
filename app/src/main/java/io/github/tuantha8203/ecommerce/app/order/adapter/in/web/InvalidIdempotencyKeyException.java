package io.github.tuantha8203.ecommerce.app.order.adapter.in.web;

class InvalidIdempotencyKeyException extends RuntimeException {

    InvalidIdempotencyKeyException() {
        super("Idempotency-Key phải gồm 1–64 ký tự chữ, số, '-' hoặc '_' (ví dụ một UUID)");
    }
}
