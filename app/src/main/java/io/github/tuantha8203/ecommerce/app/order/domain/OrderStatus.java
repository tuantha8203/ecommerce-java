package io.github.tuantha8203.ecommerce.app.order.domain;

import java.util.Map;
import java.util.Set;

/**
 * Trạng thái của đơn hàng và bảng chuyển trạng thái hợp lệ: MỘT chỗ duy nhất định nghĩa vòng đời.
 * Mọi cặp (từ, đến) không có trong bảng đều bị cấm.
 */
public enum OrderStatus {
    PENDING,
    PAID,
    SHIPPED,
    DELIVERED,
    CANCELLED;

    /**
     * Khởi tạo sau các hằng enum nên tham chiếu được chúng.
     */
    private static final Map<OrderStatus, Set<OrderStatus>> TRANSITIONS = Map.of(
            PENDING,
            Set.of(PAID, CANCELLED),
            PAID,
            Set.of(SHIPPED, CANCELLED),
            SHIPPED,
            Set.of(DELIVERED),
            DELIVERED,
            Set.of(),
            CANCELLED,
            Set.of());

    public boolean canTransitionTo(OrderStatus target) {
        return TRANSITIONS.get(this).contains(target);
    }

    public Set<OrderStatus> allowedNext() {
        return TRANSITIONS.get(this);
    }

    /**
     * Trạng thái cuối: không còn bước chuyển nào.
     */
    public boolean isFinal() {
        return allowedNext().isEmpty();
    }
}
