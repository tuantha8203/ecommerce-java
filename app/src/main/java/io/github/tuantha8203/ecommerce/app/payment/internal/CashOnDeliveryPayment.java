package io.github.tuantha8203.ecommerce.app.payment.internal;

import org.springframework.stereotype.Component;

@Component
class CashOnDeliveryPayment implements PaymentMethod {

    @Override
    public String code() {
        return "COD";
    }

    @Override
    public String displayName() {
        return "Thanh toán khi nhận hàng";
    }

    /**
     * Không trừ tiền lúc này: shipper thu khi giao.
     */
    @Override
    public ChargeResult charge(ChargeRequest request) {
        return ChargeResult.pendingCollection(
                "Thu %s %s khi giao hàng".formatted(request.amount().toPlainString(), request.currency()));
    }
}
