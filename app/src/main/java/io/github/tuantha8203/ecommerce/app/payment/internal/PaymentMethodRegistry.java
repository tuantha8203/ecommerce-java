package io.github.tuantha8203.ecommerce.app.payment.internal;

import io.github.tuantha8203.ecommerce.app.payment.UnsupportedPaymentMethodException;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.stereotype.Component;

/**
 * Gom mọi strategy Spring tìm thấy thành Map code → strategy. Đây là chỗ DUY NHẤT "chọn" phương thức:
 * không có if/switch theo mã ở đâu khác. Hai strategy trùng mã → app không khởi động (lỗi lộ ra sớm).
 */
@Component
class PaymentMethodRegistry {

    private final Map<String, PaymentMethod> byCode;

    PaymentMethodRegistry(List<PaymentMethod> methods) {
        Map<String, PaymentMethod> map = new TreeMap<>();
        for (PaymentMethod method : methods) {
            PaymentMethod previous = map.put(normalize(method.code()), method);
            if (previous != null) {
                throw new IllegalStateException("Hai phương thức thanh toán trùng mã %s: %s và %s"
                        .formatted(
                                method.code(),
                                previous.getClass().getSimpleName(),
                                method.getClass().getSimpleName()));
            }
        }
        this.byCode = Collections.unmodifiableMap(map);
    }

    PaymentMethod get(String code) {
        PaymentMethod method = code == null ? null : byCode.get(normalize(code));
        if (method == null) {
            throw new UnsupportedPaymentMethodException(code, byCode.keySet());
        }
        return method;
    }

    Collection<PaymentMethod> all() {
        return byCode.values();
    }

    private static String normalize(String code) {
        return code.trim().toUpperCase(Locale.ROOT);
    }
}
