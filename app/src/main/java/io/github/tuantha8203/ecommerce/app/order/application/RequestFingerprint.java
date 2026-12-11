package io.github.tuantha8203.ecommerce.app.order.application;

import io.github.tuantha8203.ecommerce.app.order.application.port.in.PlaceOrderCommand;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Dấu vân tay của request: SHA-256 của nội dung nghiệp vụ (email + các dòng hàng theo thứ tự gửi lên + mã khuyến mãi).
 * Cùng Idempotency-Key mà khác dấu vân tay → client đã dùng lại khoá cho một ý định khác.
 */
final class RequestFingerprint {

    private RequestFingerprint() {}

    static String of(PlaceOrderCommand command) {
        String canonical = command.customerEmail() + "\n"
                + command.lines().stream()
                        .map(line -> line.productId() + ":" + line.quantity())
                        .collect(Collectors.joining(","))
                + "\n"
                + (command.promoCode() == null ? "" : command.promoCode().trim().toUpperCase(Locale.ROOT));
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(canonical.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("JVM thiếu SHA-256", e);
        }
    }
}
