package io.github.tuantha8203.ecommerce.app.payment;

public enum PaymentStatus {

    /** Đã trừ tiền (thẻ, ví). */
    CAPTURED,

    /** Chấp nhận, thu tiền sau (COD: thu khi giao hàng). */
    PENDING_COLLECTION,

    /** Bị từ chối: đơn không được thanh toán. */
    DECLINED
}
