package io.github.tuantha8203.ecommerce.app.cart;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
@DisplayName("CartPricingService")
class CartPricingServiceTest {

    @Mock
    ProductPriceRepository priceRepository;

    CartPricingService service;

    @BeforeEach
    void setUp() {
        service = new CartPricingService(priceRepository);
    }

    @Nested
    @DisplayName("Tính tạm tính")
    class Subtotal {

        @Test
        @DisplayName("cộng đơn giá × số lượng của mọi sản phẩm")
        void sumsUnitPriceTimesQuantity() {
            // Arrange: dạy mock trả về giá cho từng SKU
            when(priceRepository.findUnitPrice("AO-THUN-001")).thenReturn(Optional.of(new BigDecimal("150000")));
            when(priceRepository.findUnitPrice("QUAN-JEAN-001")).thenReturn(Optional.of(new BigDecimal("350000")));
            List<CartItem> items = List.of(new CartItem("AO-THUN-001", 2), new CartItem("QUAN-JEAN-001", 1));

            // Act
            CartTotal result = service.calculate(items);

            // Assert: 150.000 × 2 + 350.000 × 1
            assertThat(result.subtotal()).isEqualByComparingTo("650000");
        }
    }

    @Nested
    @DisplayName("Phí vận chuyển")
    class ShippingFee {

        @ParameterizedTest(name = "tạm tính {0} → phí ship {1}, tổng {2}")
        @CsvSource({"499999, 30000, 529999", "500000,     0, 500000", "500001,     0, 500001"})
        void appliesFreeShippingFromThreshold(BigDecimal subtotal, BigDecimal expectedShipping, BigDecimal expectedTotal) {
            when(priceRepository.findUnitPrice("SKU-1")).thenReturn(Optional.of(subtotal));

            CartTotal result = service.calculate(List.of(new CartItem("SKU-1", 1)));

            assertThat(result.shippingFee()).isEqualByComparingTo(expectedShipping);
            assertThat(result.total()).isEqualByComparingTo(expectedTotal);
        }
    }

    @Nested
    @DisplayName("Trường hợp lỗi")
    class Errors {

        @Test
        @DisplayName("ném ProductNotFoundException khi SKU không tồn tại")
        void throwsWhenProductNotFound() {
            when(priceRepository.findUnitPrice("KHONG-TON-TAI")).thenReturn(Optional.empty());
            List<CartItem> items = List.of(new CartItem("KHONG-TON-TAI", 1));

            assertThatThrownBy(() -> service.calculate(items)).isInstanceOf(ProductNotFoundException.class).hasMessageContaining("KHONG-TON-TAI");
        }

        @Test
        @DisplayName("ném IllegalArgumentException khi giỏ rỗng và không gọi repository")
        void throwsWhenCartIsEmpty() {
            assertThatThrownBy(() -> service.calculate(List.of())).isInstanceOf(IllegalArgumentException.class).hasMessage("cart must not be empty");

            verifyNoInteractions(priceRepository);
        }
    }
}