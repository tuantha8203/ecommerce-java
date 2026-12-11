package io.github.tuantha8203.ecommerce.app.payment.internal;

/**
 * STRATEGY: mỗi phương thức thanh toán là một class cài đặt interface này và có @Component.
 * Spring tìm thấy mọi cài đặt, PaymentMethodRegistry gom chúng theo code(). Thêm phương thức không cần sửa gì khác.
 */
public interface PaymentMethod {

    /**
     * Mã duy nhất client gửi lên, ví dụ "COD". Không phân biệt hoa thường.
     */
    String code();

    String displayName();

    ChargeResult charge(ChargeRequest request);
}
