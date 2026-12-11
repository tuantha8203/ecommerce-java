package io.github.tuantha8203.ecommerce.app.order.application.promotion;

import io.github.tuantha8203.ecommerce.app.order.domain.Money;
import io.github.tuantha8203.ecommerce.app.order.domain.Order;
import io.github.tuantha8203.ecommerce.app.order.domain.Promotion;
import io.github.tuantha8203.ecommerce.app.order.domain.PromotionNotApplicableException;
import org.springframework.stereotype.Component;

@Component
class Giam50kPromotion implements Promotion {

    private static final Money MIN_SUBTOTAL = Money.vnd(300_000);
    private static final Money DISCOUNT = Money.vnd(50_000);

    @Override
    public String code() {
        return "GIAM50K";
    }

    @Override
    public String description() {
        return "Giảm 50.000đ cho đơn từ 300.000đ";
    }

    @Override
    public Money discountFor(Order order) {
        if (MIN_SUBTOTAL.isGreaterThan(order.subtotal())) {
            throw new PromotionNotApplicableException(
                    "Đơn từ %s mới dùng được mã %s (đơn này %s)".formatted(MIN_SUBTOTAL, code(), order.subtotal()));
        }
        return DISCOUNT;
    }
}
