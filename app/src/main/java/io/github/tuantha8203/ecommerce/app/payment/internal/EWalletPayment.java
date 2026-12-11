package io.github.tuantha8203.ecommerce.app.payment.internal;

import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Ví điện tử (giả lập). Thêm vào P30 để chứng minh Open/Closed:
 * chỉ có file này (và test của nó) là mới, KHÔNG class nào khác bị sửa.
 */
@Component
class EWalletPayment implements PaymentMethod {

    @Override
    public String code() {
        return "E_WALLET";
    }

    @Override
    public String displayName() {
        return "Ví điện tử (giả lập)";
    }

    /**
     * Client mở ví, ví trả về mã phiên "wallet_…"; server dùng mã đó để trừ tiền.
     */
    @Override
    public ChargeResult charge(ChargeRequest request) {
        String token = request.token();
        if (token == null || !token.startsWith("wallet_")) {
            return ChargeResult.declined("Phiên ví điện tử không hợp lệ");
        }
        return ChargeResult.captured("ewallet_" + UUID.randomUUID(), "Đã trừ tiền trong ví");
    }
}
