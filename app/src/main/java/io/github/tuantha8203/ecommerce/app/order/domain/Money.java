package io.github.tuantha8203.ecommerce.app.order.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Currency;
import java.util.Objects;

/**
 * Value object: số tiền + tiền tệ. Bất biến, so sánh bằng GIÁ TRỊ.
 * Số tiền luôn được chuẩn hoá về đúng số chữ số thập phân của tiền tệ (VND: 0, USD: 2),
 * nên 150000 và 150000.00 là CÙNG một Money (BigDecimal.equals thì coi là khác).
 * Hiện chưa cho phép số âm; giảm giá/hoàn tiền (P30) sẽ xem lại.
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
            throw new IllegalArgumentException("%s không có phần lẻ như %s".formatted(currency.getCurrencyCode(), amount.toPlainString()), e);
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

    public Money times(int quantity) {
        return new Money(amount.multiply(BigDecimal.valueOf(quantity)), currency);
    }

    public boolean isGreaterThan(Money other) {
        requireSameCurrency(other);
        return amount.compareTo(other.amount) > 0;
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