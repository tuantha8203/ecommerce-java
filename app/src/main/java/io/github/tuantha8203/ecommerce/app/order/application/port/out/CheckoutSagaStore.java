package io.github.tuantha8203.ecommerce.app.order.application.port.out;

import io.github.tuantha8203.ecommerce.app.order.application.CheckoutSagaState;
import java.util.Optional;

/**
 * Port ra (P47): lưu trạng thái saga checkout. Gọi trong transaction của use case: trạng thái mới và lệnh tiếp theo
 * (outbox) commit cùng nhau.
 */
public interface CheckoutSagaStore {

    void start(Long orderId, CheckoutSagaState state);

    /** Rỗng: đơn tạo TRƯỚC P47 (giữ hàng đồng bộ, không có saga). */
    Optional<CheckoutSagaState> stateOf(Long orderId);

    /**
     * Chuyển trạng thái CHỈ KHI saga đang ở {@code from} (UPDATE … WHERE state = from).
     *
     * @return false nếu saga không còn ở {@code from}: trả lời đến trùng, đến muộn, hoặc đã có xử lý khác chen trước
     */
    boolean transition(Long orderId, CheckoutSagaState from, CheckoutSagaState to);
}
