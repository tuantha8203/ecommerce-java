package io.github.tuantha8203.ecommerce.app.order.application.port.out;

import io.github.tuantha8203.ecommerce.app.order.domain.Money;

/**
 * Port ra: thu tiền cho đơn. Application không biết module payment hay các phương thức cụ thể.
 */
public interface PaymentGateway {

    /**
     * @throws io.github.tuantha8203.ecommerce.app.order.application.InvalidPaymentMethodException mã không hỗ trợ
     */
    PaymentOutcome pay(Long orderId, Money amount, String method, String paymentToken);

    record PaymentOutcome(Long paymentId, String method, String status, boolean accepted, String message) {
    }
}