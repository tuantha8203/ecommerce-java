package io.github.tuantha8203.ecommerce.app.order.domain;

/**
 * Đơn không đủ điều kiện dùng mã: là vi phạm quy tắc nghiệp vụ → 422.
 */
public class PromotionNotApplicableException extends OrderRuleViolationException {

    public PromotionNotApplicableException(String message) {
        super(message);
    }
}
