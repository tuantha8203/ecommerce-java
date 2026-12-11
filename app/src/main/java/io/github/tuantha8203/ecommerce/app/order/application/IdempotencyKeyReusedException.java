package io.github.tuantha8203.ecommerce.app.order.application;

public class IdempotencyKeyReusedException extends RuntimeException {

    public IdempotencyKeyReusedException(String idempotencyKey) {
        super("Idempotency-Key %s đã được dùng cho một request có nội dung khác. Hãy tạo khoá mới cho đơn mới."
                .formatted(idempotencyKey));
    }
}
