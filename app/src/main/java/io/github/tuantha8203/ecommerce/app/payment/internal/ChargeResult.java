package io.github.tuantha8203.ecommerce.app.payment.internal;

import io.github.tuantha8203.ecommerce.app.payment.PaymentStatus;

public record ChargeResult(PaymentStatus status, String providerRef, String message) {

    public static ChargeResult captured(String providerRef, String message) {
        return new ChargeResult(PaymentStatus.CAPTURED, providerRef, message);
    }

    public static ChargeResult pendingCollection(String message) {
        return new ChargeResult(PaymentStatus.PENDING_COLLECTION, null, message);
    }

    public static ChargeResult declined(String message) {
        return new ChargeResult(PaymentStatus.DECLINED, null, message);
    }
}
