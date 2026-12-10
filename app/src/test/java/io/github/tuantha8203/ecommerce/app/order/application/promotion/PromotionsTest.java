package io.github.tuantha8203.ecommerce.app.order.application.promotion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.tuantha8203.ecommerce.app.order.domain.Money;
import io.github.tuantha8203.ecommerce.app.order.domain.Order;
import io.github.tuantha8203.ecommerce.app.order.domain.OrderLine;
import io.github.tuantha8203.ecommerce.app.order.domain.ProductSnapshot;
import io.github.tuantha8203.ecommerce.app.order.domain.PromotionNotApplicableException;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Mỗi strategy test riêng, không cần Spring.
 */
@DisplayName("Các khuyến mãi")
class PromotionsTest {

    private static final ProductSnapshot ITEM = new ProductSnapshot(1L, "SP-1", Money.vnd(100_000));

    @Test
    @DisplayName("SALE10: giảm 10% tạm tính")
    void sale10TakesTenPercent() {
        assertThat(new Sale10Promotion().discountFor(orderOf(3))).isEqualTo(Money.vnd(30_000));
    }

    @Test
    @DisplayName("SALE10: giảm tối đa 100.000")
    void sale10IsCapped() {
        assertThat(new Sale10Promotion().discountFor(orderOf(20))).isEqualTo(Money.vnd(100_000)); // 10% của 2tr = 200k
    }

    @Test
    @DisplayName("GIAM50K: đơn dưới 300.000 không dùng được; từ 300.000 giảm 50.000")
    void giam50kRequiresMinimumSubtotal() {
        Giam50kPromotion promotion = new Giam50kPromotion();

        assertThatThrownBy(() -> promotion.discountFor(orderOf(2))).isInstanceOf(PromotionNotApplicableException.class);
        assertThat(promotion.discountFor(orderOf(3))).isEqualTo(Money.vnd(50_000));
    }

    private static Order orderOf(int quantity) {
        return Order.place("khach@example.com", List.of(OrderLine.of(ITEM, quantity)));
    }
}