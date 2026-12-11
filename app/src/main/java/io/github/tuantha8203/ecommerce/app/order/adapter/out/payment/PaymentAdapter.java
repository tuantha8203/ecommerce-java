package io.github.tuantha8203.ecommerce.app.order.adapter.out.payment;

import io.github.tuantha8203.ecommerce.app.order.application.InvalidPaymentMethodException;
import io.github.tuantha8203.ecommerce.app.order.application.port.out.PaymentGateway;
import io.github.tuantha8203.ecommerce.app.order.domain.Money;
import io.github.tuantha8203.ecommerce.app.payment.PaymentReceipt;
import io.github.tuantha8203.ecommerce.app.payment.PaymentRequest;
import io.github.tuantha8203.ecommerce.app.payment.PaymentStatus;
import io.github.tuantha8203.ecommerce.app.payment.Payments;
import io.github.tuantha8203.ecommerce.app.payment.UnsupportedPaymentMethodException;
import org.springframework.stereotype.Component;

/**
 * Cài đặt port PaymentGateway bằng API của module payment: đổi Money ↔ số + mã tiền tệ, dịch lỗi.
 */
@Component
class PaymentAdapter implements PaymentGateway {

    private final Payments payments;

    PaymentAdapter(Payments payments) {
        this.payments = payments;
    }

    @Override
    public PaymentOutcome pay(Long orderId, Money amount, String method, String paymentToken) {
        try {
            PaymentReceipt receipt = payments.pay(new PaymentRequest(
                    orderId, amount.amount(), amount.currency().getCurrencyCode(), method, paymentToken));
            return new PaymentOutcome(
                    receipt.paymentId(),
                    receipt.method(),
                    receipt.status().name(),
                    receipt.status() != PaymentStatus.DECLINED,
                    receipt.message());
        } catch (UnsupportedPaymentMethodException e) {
            throw new InvalidPaymentMethodException(e.getMessage());
        }
    }
}
