package io.github.tuantha8203.ecommerce.app.order.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Currency;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Domain là Java thuần: test không cần Spring, database hay container.
 */
@DisplayName("Order (aggregate)")
class OrderTest {

    private static final String EMAIL = "khach@example.com";
    private static final ProductSnapshot SHIRT = new ProductSnapshot(1L, "AO-1", Money.vnd(150_000));
    private static final ProductSnapshot JEANS = new ProductSnapshot(2L, "QUAN-1", Money.vnd(450_000));
    private static final ProductSnapshot PHONE = new ProductSnapshot(3L, "DT-1", Money.vnd(9_000_000));

    @Test
    @DisplayName("tổng tiền được tính từ các dòng; đơn mới chưa có id")
    void totalIsComputedFromLines() {
        Order order = Order.place(EMAIL, List.of(OrderLine.of(SHIRT, 2), OrderLine.of(JEANS, 1)));

        assertThat(order.total()).isEqualTo(Money.vnd(750_000));
        assertThat(order.currency()).isEqualTo(Money.VND);
        assertThat(order.id()).isNull();
    }

    @Test
    @DisplayName("đơn không có dòng hàng nào bị từ chối")
    void orderWithoutLinesIsRejected() {
        assertThatThrownBy(() -> Order.place(EMAIL, List.of())).isInstanceOf(OrderRuleViolationException.class);
    }

    @Test
    @DisplayName("số lượng 0 bị từ chối ngay khi tạo dòng hàng")
    void nonPositiveQuantityIsRejected() {
        assertThatThrownBy(() -> OrderLine.of(SHIRT, 0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("quá 50 dòng hàng bị từ chối")
    void tooManyLinesIsRejected() {
        List<OrderLine> lines = Collections.nCopies(Order.MAX_LINES + 1, OrderLine.of(SHIRT, 1));

        assertThatThrownBy(() -> Order.place(EMAIL, lines)).isInstanceOf(OrderRuleViolationException.class);
    }

    @Test
    @DisplayName("đặt đơn vượt 500 triệu bị từ chối")
    void totalAboveLimitIsRejectedOnPlace() {
        List<OrderLine> lines = List.of(OrderLine.of(PHONE, 56)); // 504 triệu

        assertThatThrownBy(() -> Order.place(EMAIL, lines))
                .isInstanceOf(OrderRuleViolationException.class)
                .hasMessageContaining("500000000 VND");
    }

    @Test
    @DisplayName("đọc lại đơn đã lưu KHÔNG áp hạn mức khi đặt: đổi chính sách không làm hỏng đơn cũ")
    void restoreDoesNotApplyPlacePolicy() {
        Order order = Order.restore(1L, EMAIL, List.of(OrderLine.of(PHONE, 56)), OrderStatus.PENDING);

        assertThat(order.total()).isEqualTo(Money.vnd(504_000_000));
    }

    @Test
    @DisplayName("các dòng khác tiền tệ bị từ chối")
    void mixedCurrenciesAreRejected() {
        OrderLine usdLine = new OrderLine(9L, "USD-1", Money.of(BigDecimal.TEN, Currency.getInstance("USD")), 1);

        assertThatThrownBy(() -> Order.place(EMAIL, List.of(OrderLine.of(SHIRT, 1), usdLine)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("bên ngoài không sửa được đơn sau khi tạo, kể cả qua list đã truyền vào")
    void callerCannotChangeOrderAfterCreation() {
        List<OrderLine> input = new ArrayList<>(List.of(OrderLine.of(SHIRT, 1)));
        Order order = Order.place(EMAIL, input);

        input.add(OrderLine.of(JEANS, 1));

        assertThat(order.lines()).hasSize(1);
        assertThat(order.total()).isEqualTo(Money.vnd(150_000));
        assertThatThrownBy(() -> order.lines().add(OrderLine.of(JEANS, 1)))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    @DisplayName("đơn mới là PENDING; mỗi bước chuyển trả về đơn MỚI, đơn cũ giữ nguyên")
    void transitionsReturnNewInstances() {
        Order pending = Order.place(EMAIL, List.of(OrderLine.of(SHIRT, 1)));

        Order paid = pending.pay();

        assertThat(pending.status()).isEqualTo(OrderStatus.PENDING);
        assertThat(paid.status()).isEqualTo(OrderStatus.PAID);
        assertThat(paid.total()).isEqualTo(pending.total());
        assertThat(paid.ship().deliver().status()).isEqualTo(OrderStatus.DELIVERED);
    }

    @Test
    @DisplayName("không huỷ được đơn đã giao đi: thông điệp nêu rõ từ đâu sang đâu")
    void shippedOrderCannotBeCancelled() {
        Order shipped = Order.restore(7L, EMAIL, List.of(OrderLine.of(SHIRT, 1)), OrderStatus.SHIPPED);

        assertThatThrownBy(shipped::cancel)
                .isInstanceOf(IllegalOrderStatusTransitionException.class)
                .hasMessage("Đơn #7 đang ở trạng thái SHIPPED, không thể chuyển sang CANCELLED");
    }

    @Test
    @DisplayName("đơn đã huỷ là trạng thái cuối: không thanh toán được nữa")
    void cancelledOrderIsFinal() {
        Order cancelled = Order.restore(8L, EMAIL, List.of(OrderLine.of(SHIRT, 1)), OrderStatus.CANCELLED);

        assertThatThrownBy(cancelled::pay).isInstanceOf(IllegalOrderStatusTransitionException.class);
    }

    @Test
    @DisplayName("áp khuyến mãi: total = subtotal − discount, ghi nhớ mã")
    void promotionReducesTotal() {
        Order order = Order.place(EMAIL, List.of(OrderLine.of(SHIRT, 2))) // 300.000
                .applyPromotion("SALE10", Money.vnd(30_000));

        assertThat(order.subtotal()).isEqualTo(Money.vnd(300_000));
        assertThat(order.discount()).isEqualTo(Money.vnd(30_000));
        assertThat(order.total()).isEqualTo(Money.vnd(270_000));
        assertThat(order.promoCode()).isEqualTo("SALE10");
        assertThat(order.pay().total()).isEqualTo(Money.vnd(270_000)); // giảm giá đi theo qua các bước chuyển
    }

    @Test
    @DisplayName("mỗi đơn chỉ một mã")
    void onlyOnePromotionPerOrder() {
        Order order = Order.place(EMAIL, List.of(OrderLine.of(SHIRT, 2))).applyPromotion("SALE10", Money.vnd(30_000));

        assertThatThrownBy(() -> order.applyPromotion("GIAM50K", Money.vnd(50_000)))
                .isInstanceOf(OrderRuleViolationException.class);
    }

    @Test
    @DisplayName("giảm giá vượt quá tạm tính bị từ chối")
    void discountCannotExceedSubtotal() {
        Order order = Order.place(EMAIL, List.of(OrderLine.of(SHIRT, 1))); // 150.000

        assertThatThrownBy(() -> order.applyPromotion("X", Money.vnd(200_000)))
                .isInstanceOf(OrderRuleViolationException.class);
    }
}
