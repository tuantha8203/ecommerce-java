package io.github.tuantha8203.ecommerce.app.order.application;

/**
 * Một request khác với cùng Idempotency-Key vừa commit trước: lần thử sau sẽ tìm thấy và trả lại đơn đó.
 */
public class ConcurrentIdempotentRequestException extends RuntimeException {

    public ConcurrentIdempotentRequestException(String customerEmail, String idempotencyKey) {
        super("Request cùng Idempotency-Key %s của %s đang được xử lý song song"
                .formatted(idempotencyKey, customerEmail));
    }
}
