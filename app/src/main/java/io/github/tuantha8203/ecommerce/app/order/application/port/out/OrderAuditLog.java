package io.github.tuantha8203.ecommerce.app.order.application.port.out;

/**
 * Port ra: ghi nhận yêu cầu đặt hàng.
 * Yêu cầu nghiệp vụ: bản ghi phải còn lại kể cả khi đặt hàng thất bại.
 * Cách đảm bảo (transaction riêng, REQUIRES_NEW) là việc của adapter.
 */
public interface OrderAuditLog {

    void record(String customerEmail, String event);
}
