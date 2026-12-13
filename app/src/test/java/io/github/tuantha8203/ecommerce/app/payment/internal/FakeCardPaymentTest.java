package io.github.tuantha8203.ecommerce.app.payment.internal;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.tuantha8203.ecommerce.app.payment.PaymentStatus;
import java.math.BigDecimal;
import java.time.Duration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Thẻ giả lập")
class FakeCardPaymentTest {

    private final FakeCardPayment card = new FakeCardPayment(Duration.ofMillis(50), Duration.ofSeconds(1));

    @Test
    @DisplayName("tok_ok: trừ tiền, có mã tham chiếu của cổng")
    void okTokenIsCaptured() {
        ChargeResult result = card.charge(request("tok_ok"));

        assertThat(result.status()).isEqualTo(PaymentStatus.CAPTURED);
        assertThat(result.providerRef()).startsWith("fake_");
    }

    @Test
    @DisplayName("tok_declined: bị từ chối")
    void declinedTokenIsDeclined() {
        assertThat(card.charge(request("tok_declined")).status()).isEqualTo(PaymentStatus.DECLINED);
    }

    @Test
    @DisplayName("gửi số thẻ thật: từ chối, nhắc dùng token")
    void rawCardNumberIsRefused() {
        ChargeResult result = card.charge(request("4242 4242 4242 4242"));

        assertThat(result.status()).isEqualTo(PaymentStatus.DECLINED);
        assertThat(result.message()).contains("token");
    }

    private static ChargeRequest request(String token) {
        return new ChargeRequest(1L, new BigDecimal("100000"), "VND", token);
    }
}
