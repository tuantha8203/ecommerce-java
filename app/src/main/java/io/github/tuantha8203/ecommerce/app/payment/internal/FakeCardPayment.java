package io.github.tuantha8203.ecommerce.app.payment.internal;

import java.util.UUID;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

/**
 * Thẻ giả lập theo kiểu Stripe: client đổi số thẻ lấy TOKEN ngay tại cổng thanh toán, server chỉ thấy token.
 * tok_ok → thành công, tok_declined → bị từ chối. Server KHÔNG BAO GIỜ nhận số thẻ thật (PCI DSS).
 */
@Component
class FakeCardPayment implements PaymentMethod {

    private static final Pattern LOOKS_LIKE_CARD_NUMBER = Pattern.compile("[0-9 -]{12,23}");

    @Override
    public String code() {
        return "FAKE_CARD";
    }

    @Override
    public String displayName() {
        return "Thẻ (giả lập)";
    }

    @Override
    public ChargeResult charge(ChargeRequest request) {
        String token = request.token();
        if (token == null || token.isBlank()) {
            return ChargeResult.declined("Thiếu token thẻ");
        }
        if (LOOKS_LIKE_CARD_NUMBER.matcher(token).matches()) {
            return ChargeResult.declined("Không gửi số thẻ lên server; hãy dùng token do cổng thanh toán cấp");
        }
        return switch (token) {
            case "tok_ok" -> ChargeResult.captured("fake_" + UUID.randomUUID(), "Đã trừ tiền thẻ");
            case "tok_declined" -> ChargeResult.declined("Thẻ bị ngân hàng từ chối");
            default -> ChargeResult.declined("Token thẻ không hợp lệ");
        };
    }
}