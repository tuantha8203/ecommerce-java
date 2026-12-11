package io.github.tuantha8203.ecommerce.app.inventory.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.tuantha8203.ecommerce.app.inventory.InsufficientStockException;
import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("StockItem")
class StockItemTest {

    private static final Instant NOW = Instant.parse("2026-12-10T00:00:00Z");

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

        assertThatThrownBy(() -> item.reserve(3, NOW))
                .isInstanceOf(InsufficientStockException.class)
                .hasMessageContaining("chỉ còn 2");
        assertThat(item.available()).isEqualTo(2);
        assertThat(item.reserved()).isZero();
    }

    @Test
    @DisplayName("tồn kho âm bị từ chối")
    void negativeAvailableIsRejected() {
        assertThatThrownBy(() -> new StockItem(1L, -1, NOW)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("nhả hàng (huỷ đơn): reserved quay lại available")
    void releaseReturnsReservedToAvailable() {
        StockItem item = new StockItem(1L, 10, NOW);
        item.reserve(3, NOW);

        item.release(3, NOW);

        assertThat(item.available()).isEqualTo(10);
        assertThat(item.reserved()).isZero();
    }

    @Test
    @DisplayName("xuất kho (giao đơn): reserved giảm, available không đổi")
    void fulfillRemovesReserved() {
        StockItem item = new StockItem(1L, 10, NOW);
        item.reserve(3, NOW);

        item.fulfill(3, NOW);

        assertThat(item.available()).isEqualTo(7);
        assertThat(item.reserved()).isZero();
    }

    @Test
    @DisplayName("nhả nhiều hơn số đang giữ: lỗi dữ liệu, trạng thái không đổi")
    void releasingMoreThanReservedIsRejected() {
        StockItem item = new StockItem(1L, 10, NOW);
        item.reserve(1, NOW);

        assertThatThrownBy(() -> item.release(2, NOW)).isInstanceOf(IllegalStateException.class);
        assertThat(item.available()).isEqualTo(9);
        assertThat(item.reserved()).isEqualTo(1);
    }
}
