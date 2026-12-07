package io.github.tuantha8203.ecommerce.app.inventory.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.tuantha8203.ecommerce.app.inventory.InsufficientStockException;

import java.time.Instant;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("StockItem")
class StockItemTest {

    private static final Instant NOW = Instant.parse("2026-12-07T00:00:00Z");

    @Test
    @DisplayName("giữ hàng: chuyển từ available sang reserved")
    void reserveMovesAvailableToReserved() {
        StockItem item = new StockItem(1L, 10, NOW);

        item.reserve(3, NOW);

        assertThat(item.available()).isEqualTo(7);
        assertThat(item.reserved()).isEqualTo(3);
    }

    @Test
    @DisplayName("giữ nhiều hơn số còn: từ chối, trạng thái không đổi")
    void reservingMoreThanAvailableIsRejected() {
        StockItem item = new StockItem(1L, 2, NOW);

        assertThatThrownBy(() -> item.reserve(3, NOW)).isInstanceOf(InsufficientStockException.class).hasMessageContaining("chỉ còn 2");
        assertThat(item.available()).isEqualTo(2);
        assertThat(item.reserved()).isZero();
    }

    @Test
    @DisplayName("tồn kho âm bị từ chối")
    void negativeAvailableIsRejected() {
        assertThatThrownBy(() -> new StockItem(1L, -1, NOW)).isInstanceOf(IllegalArgumentException.class);
    }
}