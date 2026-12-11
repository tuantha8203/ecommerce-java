package io.github.tuantha8203.ecommerce.app.order.domain;

/**
 * STRATEGY khuyến mãi: mỗi loại khuyến mãi một class. Interface nằm trong domain (Java thuần);
 * các cài đặt đăng ký với Spring ở tầng application.
 */
public interface Promotion {

    /**
     * Mã khách nhập, ví dụ "SALE10". Không phân biệt hoa thường.
     */
    String code();

    String description();

    /**
     * Số tiền được giảm cho đơn này (cùng tiền tệ, không vượt quá tạm tính).
     *
     * @throws PromotionNotApplicableException nếu đơn không đủ điều kiện
     */
    Money discountFor(Order order);
}
