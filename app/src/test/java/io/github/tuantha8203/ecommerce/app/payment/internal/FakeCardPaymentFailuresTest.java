package io.github.tuantha8203.ecommerce.app.payment.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.tuantha8203.ecommerce.app.payment.PaymentGatewayTimeoutException;
import io.github.tuantha8203.ecommerce.app.payment.PaymentGatewayUnavailableException;
import io.github.tuantha8203.ecommerce.app.payment.PaymentStatus;
import java.math.BigDecimal;
import java.time.Duration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Thẻ giả lập: sự cố cổng thanh toán (P48)")
class FakeCardPaymentFailuresTest {

    @Test
    @DisplayName("cổng chậm nhưng kịp trong read-timeout: vẫn trừ tiền")
    void slowButWithinTimeoutCaptures() {
        var card = new FakeCardPayment(Duration.ofMillis(50), Duration.ofMillis(500));

        assertThat(card.charge(request("tok_slow")).status()).isEqualTo(PaymentStatus.CAPTURED);
    }

    @Test
    @DisplayName("cổng chậm quá read-timeout: timeout sau đúng read-timeout, không chờ hết độ trễ của cổng")
    void slowerThanTimeoutTimesOut() {
        var card = new FakeCardPayment(Duration.ofSeconds(10), Duration.ofMillis(200));

        long start = System.nanoTime();
        assertThatThrownBy(() -> card.charge(request("tok_slow"))).isInstanceOf(PaymentGatewayTimeoutException.class);
        assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(Duration.ofSeconds(1));
    }

    @Test
    @DisplayName("cổng sập: lỗi 'chưa trừ tiền', thử lại an toàn")
    void unavailableGatewayFailsFast() {
        var card = new FakeCardPayment(Duration.ofSeconds(10), Duration.ofSeconds(2));

        assertThatThrownBy(() -> card.charge(request("tok_unavailable")))
                .isInstanceOf(PaymentGatewayUnavailableException.class);
    }

    private static ChargeRequest request(String token) {
        return new ChargeRequest(1L, new BigDecimal("100000"), "VND", token);
    }
}
