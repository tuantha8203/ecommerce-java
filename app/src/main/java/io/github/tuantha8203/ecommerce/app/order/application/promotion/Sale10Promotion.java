package io.github.tuantha8203.ecommerce.app.order.application.promotion;

import io.github.tuantha8203.ecommerce.app.order.domain.Money;
import io.github.tuantha8203.ecommerce.app.order.domain.Order;
import io.github.tuantha8203.ecommerce.app.order.domain.Promotion;
import org.springframework.stereotype.Component;

@Component
class Sale10Promotion implements Promotion {

    private static final Money MAX_DISCOUNT = Money.vnd(100_000);

    @Override
    public String code() {
        return "SALE10";
    }

    @Override
    public String description() {
        return "Giảm 10%, tối đa 100.000đ";
    }

    @Override
    public Money discountFor(Order order) {
        Money tenPercent = order.subtotal().percent(10);
        return tenPercent.isGreaterThan(MAX_DISCOUNT) ? MAX_DISCOUNT : tenPercent;
    }
}
