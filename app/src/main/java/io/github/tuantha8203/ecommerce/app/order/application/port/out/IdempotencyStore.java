package io.github.tuantha8203.ecommerce.app.order.application.port.out;

import java.util.Optional;

/**
 * Port ra: nhớ Idempotency-Key đã xử lý thành công, trong transaction của use case.
 */
public interface IdempotencyStore {

    Optional<StoredRequest> find(String customerEmail, String idempotencyKey);

    /**
     * Ghi ngay (không đợi commit).
     *
     * @throws io.github.tuantha8203.ecommerce.app.order.application.ConcurrentIdempotentRequestException nếu một request khác cùng khoá đã ghi trước
     */
    void save(String customerEmail, String idempotencyKey, String requestHash, Long orderId);

    record StoredRequest(String requestHash, Long orderId) {
    }
}