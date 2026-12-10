package io.github.tuantha8203.ecommerce.app.shipping;

import java.math.BigDecimal;

record CarrierQuote(String carrier, BigDecimal fee, int etaDays) {
}