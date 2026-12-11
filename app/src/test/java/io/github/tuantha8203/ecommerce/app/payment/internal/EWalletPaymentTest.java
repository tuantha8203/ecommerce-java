package io.github.tuantha8203.ecommerce.app.payment.internal;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.tuantha8203.ecommerce.app.payment.PaymentStatus;
import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Ví điện tử (giả lập)")
class EWalletPaymentTest {

    private final EWalletPayment wallet = new EWalletPayment();

    @Test
    @DisplayName("phiên hợp lệ: trừ tiền")
    void validSessionIsCaptured() {
        ChargeResult result = wallet.charge(new ChargeRequest(1L, new BigDecimal("100000"), "VND", "wallet_abc"));

        assertThat(result.status()).isEqualTo(PaymentStatus.CAPTURED);
        assertThat(result.providerRef()).startsWith("ewallet_");
    }

    @Test
    @DisplayName("phiên không hợp lệ: bị từ chối")
    void invalidSessionIsDeclined() {
        assertThat(wallet.charge(new ChargeRequest(1L, new BigDecimal("100000"), "VND", "tok_ok"))
                        .status())
                .isEqualTo(PaymentStatus.DECLINED);
    }
}
