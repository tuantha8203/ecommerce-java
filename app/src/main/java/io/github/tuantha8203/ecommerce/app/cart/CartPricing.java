package io.github.tuantha8203.ecommerce.app.cart;

import java.math.BigDecimal;

/**
 * Quy tắc phí giao hàng. Java thuần, test không cần Spring.
 */
final class CartPricing {

    static final BigDecimal FREE_SHIPPING_THRESHOLD = new BigDecimal("500000");
    static final BigDecimal SHIPPING_FEE = new BigDecimal("30000");

    private CartPricing() {
    }

    static BigDecimal shippingFee(BigDecimal subtotal) {
        if (subtotal.signum() == 0) {
            return BigDecimal.ZERO; // giỏ rỗng: không có gì để giao
        }
        return subtotal.compareTo(FREE_SHIPPING_THRESHOLD) >= 0 ? BigDecimal.ZERO : SHIPPING_FEE;
    }
}