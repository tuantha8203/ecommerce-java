package io.github.tuantha8203.ecommerce.app.payment.internal;

import io.github.tuantha8203.ecommerce.app.payment.PaymentGatewayTimeoutException;
import io.github.tuantha8203.ecommerce.app.payment.PaymentGatewayUnavailableException;
import java.time.Duration;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Thẻ giả lập theo kiểu Stripe: client đổi số thẻ lấy TOKEN ngay tại cổng thanh toán, server chỉ thấy token.
 * tok_ok → thành công, tok_declined → bị từ chối. Server KHÔNG BAO GIỜ nhận số thẻ thật (PCI DSS).
 * P48 – giả lập sự cố: tok_slow → cổng trả lời sau slow-latency; tok_unavailable → không kết nối được cổng.
 */
@Component
class FakeCardPayment implements PaymentMethod {

    private static final Pattern LOOKS_LIKE_CARD_NUMBER = Pattern.compile("[0-9 -]{12,23}");

    private final Duration slowLatency;
    private final Duration readTimeout;

    /** tok_flaky: đơn nào đã "sập" một lần thì lần sau cổng chạy bình thường. */
    private final Set<Long> flakyFailedOnce = ConcurrentHashMap.newKeySet();

    FakeCardPayment(
            @Value("${payment.fake-card.slow-latency:10s}") Duration slowLatency,
            @Value("${payment.fake-card.read-timeout:2s}") Duration readTimeout) {
        this.slowLatency = slowLatency;
        this.readTimeout = readTimeout;
    }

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
            case "tok_slow" -> slowCapture();
            case "tok_unavailable" ->
                throw new PaymentGatewayUnavailableException("Không kết nối được cổng thẻ (giả lập)");
            case "tok_flaky" -> flaky(request);
            default -> ChargeResult.declined("Token thẻ không hợp lệ");
        };
    }

    /** Cổng chập chờn: lần đầu cho mỗi đơn thì không kết nối được, lần sau OK – lỗi tạm thời, retry xử lý được. */
    private ChargeResult flaky(ChargeRequest request) {
        if (flakyFailedOnce.add(request.orderId())) {
            throw new PaymentGatewayUnavailableException("Cổng thẻ chập chờn (giả lập), thử lại sẽ được");
        }
        return ChargeResult.captured("fake_" + UUID.randomUUID(), "Đã trừ tiền thẻ (sau khi thử lại)");
    }

    /**
     * Cổng chậm: nhà cung cấp trả lời sau slowLatency, nhưng client chỉ chờ readTimeout (như read-timeout ở P41).
     * Quá thời gian → timeout: không biết cổng đã trừ tiền chưa.
     */
    private ChargeResult slowCapture() {
        if (slowLatency.compareTo(readTimeout) > 0) {
            sleep(readTimeout);
            throw new PaymentGatewayTimeoutException(
                    "Cổng thẻ không trả lời trong " + readTimeout.toMillis() + " ms (giả lập)");
        }
        sleep(slowLatency);
        return ChargeResult.captured("fake_" + UUID.randomUUID(), "Đã trừ tiền thẻ (chậm)");
    }

    private static void sleep(Duration duration) {
        try {
            Thread.sleep(duration);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new PaymentGatewayUnavailableException("Bị ngắt khi chờ cổng thẻ");
        }
    }
}
