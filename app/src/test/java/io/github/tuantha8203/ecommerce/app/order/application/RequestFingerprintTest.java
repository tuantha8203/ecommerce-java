package io.github.tuantha8203.ecommerce.app.order.application;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.tuantha8203.ecommerce.app.order.application.port.in.PlaceOrderCommand;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Dấu vân tay của request đặt hàng")
class RequestFingerprintTest {

    @Test
    @DisplayName("cùng nội dung: cùng dấu vân tay, 64 ký tự hex; khoá không ảnh hưởng")
    void sameContentSameFingerprint() {
        String first = RequestFingerprint.of(command(2, "k1"));
        String second = RequestFingerprint.of(command(2, "k2"));

        assertThat(first).isEqualTo(second).hasSize(64).matches("[0-9a-f]+");
    }

    @Test
    @DisplayName("khác số lượng: khác dấu vân tay")
    void differentQuantityDifferentFingerprint() {
        assertThat(RequestFingerprint.of(command(2, "k"))).isNotEqualTo(RequestFingerprint.of(command(3, "k")));
    }

    private static PlaceOrderCommand command(int quantity, String key) {
        return new PlaceOrderCommand("khach@example.com", List.of(new PlaceOrderCommand.Line(1L, quantity)), key);
    }
}