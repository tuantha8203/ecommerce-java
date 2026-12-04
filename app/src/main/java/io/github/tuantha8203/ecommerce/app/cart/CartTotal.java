package io.github.tuantha8203.ecommerce.app.cart;

import java.math.BigDecimal;

public record CartTotal(BigDecimal subtotal, BigDecimal shippingFee, BigDecimal total) {
}