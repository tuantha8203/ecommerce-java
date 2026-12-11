package io.github.tuantha8203.ecommerce.app.payment;

import java.math.BigDecimal;

/**
 * token: do cổng thanh toán cấp ở phía client (không bao giờ là số thẻ).
 * toString che token: record mặc định in mọi field, một dòng log lỡ tay là lộ token.
 */
public record PaymentRequest(Long orderId, BigDecimal amount, String currency, String method, String token) {

    @Override
    public String toString() {
        return "PaymentRequest[orderId=%d, amount=%s %s, method=%s, token=%s]"
                .formatted(orderId, amount, currency, method, token == null ? null : "***");
    }
}
