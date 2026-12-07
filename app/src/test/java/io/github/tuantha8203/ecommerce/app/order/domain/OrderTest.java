package io.github.tuantha8203.ecommerce.app.order.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Domain là Java thuần: test không cần Spring, database hay container, chạy trong vài mili giây.
 */
@DisplayName("Order (domain)")
class OrderTest {

    private static final ProductSnapshot SHIRT = new ProductSnapshot(1L, "AO-1", new BigDecimal("150000"));
    private static final ProductSnapshot JEANS = new ProductSnapshot(2L, "QUAN-1", new BigDecimal("450000"));

    @Test
    @DisplayName("tổng tiền được tính từ các dòng; đơn mới chưa có id")
    void totalIsComputedFromLines() {
        Order order = Order.place("khach@example.com", List.of(OrderLine.of(SHIRT, 2), OrderLine.of(JEANS, 1)));

        assertThat(order.total()).isEqualByComparingTo("750000");
        assertThat(order.id()).isNull();
    }

    @Test
    @DisplayName("đơn không có dòng hàng nào bị từ chối")
    void orderWithoutLinesIsRejected() {
        assertThatThrownBy(() -> Order.place("khach@example.com", List.of())).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("số lượng 0 bị từ chối ngay khi tạo dòng hàng")
    void nonPositiveQuantityIsRejected() {
        assertThatThrownBy(() -> OrderLine.of(SHIRT, 0)).isInstanceOf(IllegalArgumentException.class);
    }
}