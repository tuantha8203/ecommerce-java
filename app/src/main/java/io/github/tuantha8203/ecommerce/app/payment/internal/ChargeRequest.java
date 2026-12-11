package io.github.tuantha8203.ecommerce.app.payment.internal;

import java.math.BigDecimal;

public record ChargeRequest(Long orderId, BigDecimal amount, String currency, String token) {

    @Override
    public String toString() {
        return "ChargeRequest[orderId=%d, amount=%s %s, token=%s]"
                .formatted(orderId, amount, currency, token == null ? null : "***");
    }
}
