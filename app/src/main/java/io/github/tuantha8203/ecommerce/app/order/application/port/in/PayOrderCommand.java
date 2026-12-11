package io.github.tuantha8203.ecommerce.app.order.application.port.in;

public record PayOrderCommand(Long orderId, String method, String paymentToken) {

    @Override
    public String toString() {
        return "PayOrderCommand[orderId=%d, method=%s, paymentToken=%s]"
                .formatted(orderId, method, paymentToken == null ? null : "***");
    }
}
