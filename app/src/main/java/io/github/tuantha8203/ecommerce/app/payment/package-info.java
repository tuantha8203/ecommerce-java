/**
 * Module Payment: thu tiền cho đơn hàng. Mỗi phương thức thanh toán là một Strategy (PaymentMethod) trong payment.internal.
 * Thêm phương thức = thêm một class @Component, không sửa class nào khác.
 * API công khai: Payments, PaymentRequest, PaymentReceipt, PaymentStatus, UnsupportedPaymentMethodException.
 */
@ApplicationModule(
        displayName = "Payment",
        allowedDependencies = {})
package io.github.tuantha8203.ecommerce.app.payment;

import org.springframework.modulith.ApplicationModule;
