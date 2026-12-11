package io.github.tuantha8203.ecommerce.app.order.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Currency;
import java.util.Objects;

/**
 * Value object: số tiền + tiền tệ. Bất biến, so sánh bằng GIÁ TRỊ.
 * Số tiền luôn được chuẩn hoá về đúng số chữ số thập phân của tiền tệ (VND: 0, USD: 2),
 * nên 150000 và 150000.00 là CÙNG một Money (BigDecimal.equals thì coi là khác).
 * Không cho phép số âm: kết quả âm của minus là lỗi.
 */
public record Money(BigDecimal amount, Currency currency) {

    public static final Currency VND = Currency.getInstance("VND");

    public Money {
        Objects.requireNonNull(amount, "amount");
        Objects.requireNonNull(currency, "currency");
        if (amount.signum() < 0) {
            throw new IllegalArgumentException("Số tiền không được âm: " + amount);
        }
        try {
            amount = amount.setScale(currency.getDefaultFractionDigits(), RoundingMode.UNNECESSARY);
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException(
                    "%s không có phần lẻ như %s".formatted(currency.getCurrencyCode(), amount.toPlainString()), e);
        }
    }

    public static Money of(BigDecimal amount, Currency currency) {
        return new Money(amount, currency);
    }

    public static Money vnd(long amount) {
        return new Money(BigDecimal.valueOf(amount), VND);
    }

    public static Money vnd(BigDecimal amount) {
        return new Money(amount, VND);
    }

    public static Money zero(Currency currency) {
        return new Money(BigDecimal.ZERO, currency);
    }

    public Money plus(Money other) {
        requireSameCurrency(other);
        return new Money(amount.add(other.amount), currency);
    }

    public Money minus(Money other) {
        requireSameCurrency(other);
        return new Money(amount.subtract(other.amount), currency);
    }

    public Money times(int quantity) {
        return new Money(amount.multiply(BigDecimal.valueOf(quantity)), currency);
    }

    /**
     * percent% của số tiền, làm tròn XUỐNG tới đơn vị nhỏ nhất của tiền tệ (giảm giá không bao giờ vượt quá %).
     */
    public Money percent(int percent) {
        BigDecimal value = amount.multiply(BigDecimal.valueOf(percent))
                .divide(BigDecimal.valueOf(100), currency.getDefaultFractionDigits(), RoundingMode.DOWN);
        return new Money(value, currency);
    }

    public boolean isGreaterThan(Money other) {
        requireSameCurrency(other);
        return amount.compareTo(other.amount) > 0;
    }

    public boolean isZero() {
        return amount.signum() == 0;
    }

    private void requireSameCurrency(Money other) {
        if (!currency.equals(other.currency)) {
            throw new IllegalArgumentException("Không thể tính %s với %s".formatted(this, other));
        }
    }

    @Override
    public String toString() {
        return amount.toPlainString() + " " + currency.getCurrencyCode();
    }
}
