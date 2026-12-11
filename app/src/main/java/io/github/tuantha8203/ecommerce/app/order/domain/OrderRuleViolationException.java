package io.github.tuantha8203.ecommerce.app.order.domain;

/**
 * Vi phạm quy tắc nghiệp vụ của đơn hàng: dữ liệu vào hợp lệ về hình thức nhưng nghiệp vụ không cho phép.
 * Thuộc domain (Java thuần); adapter web dịch thành 422.
 */
public class OrderRuleViolationException extends RuntimeException {

    public OrderRuleViolationException(String message) {
        super(message);
    }
}
