package io.github.tuantha8203.ecommerce.app.payment.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.tuantha8203.ecommerce.app.payment.UnsupportedPaymentMethodException;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Registry các phương thức thanh toán")
class PaymentMethodRegistryTest {

    @Test
    @DisplayName("tìm theo mã, không phân biệt hoa thường")
    void resolvesByCodeIgnoringCase() {
        PaymentMethodRegistry registry = new PaymentMethodRegistry(List.of(
                new CashOnDeliveryPayment(), new FakeCardPayment(Duration.ofMillis(50), Duration.ofSeconds(1))));

        assertThat(registry.get(" cod ")).isInstanceOf(CashOnDeliveryPayment.class);
        assertThat(registry.get("fake_card")).isInstanceOf(FakeCardPayment.class);
    }

    @Test
    @DisplayName("mã không có: lỗi liệt kê các mã đang hỗ trợ")
    void unknownCodeIsRejected() {
        PaymentMethodRegistry registry = new PaymentMethodRegistry(List.of(new CashOnDeliveryPayment()));

        assertThatThrownBy(() -> registry.get("BITCOIN"))
                .isInstanceOf(UnsupportedPaymentMethodException.class)
                .hasMessageContaining("BITCOIN")
                .hasMessageContaining("COD");
    }

    @Test
    @DisplayName("hai strategy trùng mã: lỗi ngay khi khởi tạo")
    void duplicateCodesFailFast() {
        assertThatThrownBy(() ->
                        new PaymentMethodRegistry(List.of(new CashOnDeliveryPayment(), new CashOnDeliveryPayment())))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("trùng mã COD");
    }
}
