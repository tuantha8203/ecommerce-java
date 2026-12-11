package io.github.tuantha8203.ecommerce.app.order.domain;

import static io.github.tuantha8203.ecommerce.app.order.domain.OrderStatus.CANCELLED;
import static io.github.tuantha8203.ecommerce.app.order.domain.OrderStatus.DELIVERED;
import static io.github.tuantha8203.ecommerce.app.order.domain.OrderStatus.PAID;
import static io.github.tuantha8203.ecommerce.app.order.domain.OrderStatus.PENDING;
import static io.github.tuantha8203.ecommerce.app.order.domain.OrderStatus.SHIPPED;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * DoD P29: "test đủ mọi transition". Duyệt cả 5 × 5 = 25 cặp (từ, đến), kể cả chuyển sang chính nó.
 * Bảng ALLOWED dưới đây CỐ Ý viết lại độc lập với code: nó là đặc tả, code phải khớp đặc tả.
 */
@DisplayName("Máy trạng thái của đơn hàng")
class OrderStatusTest {

    private static final Set<List<OrderStatus>> ALLOWED = Set.of(
            List.of(PENDING, PAID),
            List.of(PENDING, CANCELLED),
            List.of(PAID, SHIPPED),
            List.of(PAID, CANCELLED),
            List.of(SHIPPED, DELIVERED));

    static Stream<Arguments> allPairs() {
        return Arrays.stream(OrderStatus.values())
                .flatMap(from -> Arrays.stream(OrderStatus.values())
                        .map(to -> Arguments.of(from, to, ALLOWED.contains(List.of(from, to)))));
    }

    @ParameterizedTest(name = "{0} → {1}: {2}")
    @MethodSource("allPairs")
    void transitionTable(OrderStatus from, OrderStatus to, boolean allowed) {
        assertThat(from.canTransitionTo(to)).isEqualTo(allowed);
    }

    @Test
    @DisplayName("đúng 5 bước chuyển hợp lệ; DELIVERED và CANCELLED là trạng thái cuối")
    void fiveTransitionsAndTwoFinalStates() {
        assertThat(Arrays.stream(OrderStatus.values())
                        .mapToInt(status -> status.allowedNext().size())
                        .sum())
                .isEqualTo(5);
        assertThat(Arrays.stream(OrderStatus.values()).filter(OrderStatus::isFinal))
                .containsExactlyInAnyOrder(DELIVERED, CANCELLED);
    }
}
