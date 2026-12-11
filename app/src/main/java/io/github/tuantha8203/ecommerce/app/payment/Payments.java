package io.github.tuantha8203.ecommerce.app.payment;

/** API của module payment cho module khác. */
public interface Payments {

    /**
     * Thu tiền, TRONG transaction của người gọi. Bị từ chối KHÔNG phải exception: trả biên lai DECLINED (vẫn được lưu).
     *
     * @throws UnsupportedPaymentMethodException nếu không có phương thức với mã này
     */
    PaymentReceipt pay(PaymentRequest request);
}
