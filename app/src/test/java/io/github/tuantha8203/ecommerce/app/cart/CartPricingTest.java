package io.github.tuantha8203.ecommerce.app.cart;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Phí giao hàng")
class CartPricingTest {

    @Test
    @DisplayName("dưới 500000: phí 30000")
    void belowThresholdPaysShipping() {
        assertThat(CartPricing.shippingFee(new BigDecimal("499999"))).isEqualByComparingTo("30000");
    }

    @Test
    @DisplayName("từ 500000 trở lên: miễn phí")
    void atThresholdShipsFree() {
        assertThat(CartPricing.shippingFee(new BigDecimal("500000"))).isEqualByComparingTo("0");
    }

    @Test
    @DisplayName("giỏ rỗng: không tính phí")
    void emptyCartHasNoShipping() {
        assertThat(CartPricing.shippingFee(BigDecimal.ZERO)).isEqualByComparingTo("0");
    }
}