package io.github.tuantha8203.ecommerce.app.payment;

import java.util.Collection;

public class UnsupportedPaymentMethodException extends RuntimeException {

    public UnsupportedPaymentMethodException(String code, Collection<String> supported) {
        super("Phương thức thanh toán %s không được hỗ trợ. Hỗ trợ: %s".formatted(code, String.join(", ", supported)));
    }
}
