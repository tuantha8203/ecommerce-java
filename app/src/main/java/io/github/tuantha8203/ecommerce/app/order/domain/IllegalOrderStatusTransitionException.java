package io.github.tuantha8203.ecommerce.app.order.domain;

public class IllegalOrderStatusTransitionException extends RuntimeException {

    public IllegalOrderStatusTransitionException(Long orderId, OrderStatus from, OrderStatus to) {
        super("Đơn #%d đang ở trạng thái %s, không thể chuyển sang %s".formatted(orderId, from, to));
    }
}
