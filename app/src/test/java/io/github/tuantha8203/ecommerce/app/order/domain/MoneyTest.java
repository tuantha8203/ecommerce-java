package io.github.tuantha8203.ecommerce.app.order.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.Currency;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Money (value object)")
class MoneyTest {

    private static final Currency USD = Currency.getInstance("USD");

    @Test
    @DisplayName("150000 và 150000.00 là cùng một Money, dù BigDecimal coi là khác")
    void equalAcrossScales() {
        assertThat(new BigDecimal("150000.00")).isNotEqualTo(new BigDecimal("150000")); // equals so sánh cả scale
        assertThat(Money.vnd(new BigDecimal("150000.00"))).isEqualTo(Money.vnd(150_000));
    }

    @Test
    @DisplayName("VND không có phần lẻ: 1.5 VND bị từ chối")
    void fractionalVndIsRejected() {
        assertThatThrownBy(() -> Money.vnd(new BigDecimal("1.5"))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("USD luôn có 2 chữ số thập phân")
    void usdKeepsTwoDecimals() {
        assertThat(Money.of(new BigDecimal("10"), USD).amount().toPlainString()).isEqualTo("10.00");
    }

    @Test
    @DisplayName("số tiền âm bị từ chối")
    void negativeIsRejected() {
        assertThatThrownBy(() -> Money.vnd(-1)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("nhân và cộng trả về Money mới, giá trị đúng")
    void arithmetic() {
        assertThat(Money.vnd(150_000).times(2).plus(Money.vnd(450_000))).isEqualTo(Money.vnd(750_000));
    }

    @Test
    @DisplayName("không cộng được hai tiền tệ khác nhau")
    void differentCurrenciesCannotBeAdded() {
        assertThatThrownBy(() -> Money.vnd(1).plus(Money.of(BigDecimal.ONE, USD)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
