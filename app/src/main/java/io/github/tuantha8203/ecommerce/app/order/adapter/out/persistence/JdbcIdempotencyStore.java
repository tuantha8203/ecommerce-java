package io.github.tuantha8203.ecommerce.app.order.adapter.out.persistence;

import io.github.tuantha8203.ecommerce.app.order.application.ConcurrentIdempotentRequestException;
import io.github.tuantha8203.ecommerce.app.order.application.port.out.IdempotencyStore;
import java.util.Optional;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * JDBC thay vì JPA: INSERT chạy NGAY (không đợi flush lúc commit), nên trùng khoá chính báo lỗi ngay tại đây
 * và được dịch sang lỗi của application. JdbcClient dùng chung connection và transaction với JPA.
 */
@Repository
class JdbcIdempotencyStore implements IdempotencyStore {

    private final JdbcClient jdbc;

    JdbcIdempotencyStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<StoredRequest> find(String customerEmail, String idempotencyKey) {
        return jdbc.sql("""
                select request_hash, order_id from order_idempotency_keys
                 where customer_email = :email and idempotency_key = :key
                """)
                .param("email", customerEmail)
                .param("key", idempotencyKey)
                .query((rs, row) -> new StoredRequest(rs.getString("request_hash"), rs.getLong("order_id")))
                .optional();
    }

    @Override
    public void save(String customerEmail, String idempotencyKey, String requestHash, Long orderId) {
        try {
            jdbc.sql("""
                    insert into order_idempotency_keys (customer_email, idempotency_key, request_hash, order_id)
                    values (:email, :key, :hash, :orderId)
                    """)
                    .param("email", customerEmail)
                    .param("key", idempotencyKey)
                    .param("hash", requestHash)
                    .param("orderId", orderId)
                    .update();
        } catch (DuplicateKeyException e) {
            throw new ConcurrentIdempotentRequestException(customerEmail, idempotencyKey);
        }
    }
}
