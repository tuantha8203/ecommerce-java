package io.github.tuantha8203.ecommerce.app.cart;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@DisplayName("CartItem")
class CartItemTest {

    @Test
    @DisplayName("tạo được với SKU và số lượng hợp lệ")
    void createsValidItem() {
        CartItem item = new CartItem("AO-THUN-001", 3);

        assertThat(item.sku()).isEqualTo("AO-THUN-001");
        assertThat(item.quantity()).isEqualTo(3);
    }

    @ParameterizedTest(name = "từ chối số lượng {0}")
    @ValueSource(ints = {0, -1, -100})
    void rejectsNonPositiveQuantity(int quantity) {
        assertThatThrownBy(() -> new CartItem("AO-THUN-001", quantity)).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("quantity");
    }

    @Test
    @DisplayName("từ chối SKU rỗng")
    void rejectsBlankSku() {
        assertThatThrownBy(() -> new CartItem("  ", 1)).isInstanceOf(IllegalArgumentException.class).hasMessage("sku must not be blank");
    }
}