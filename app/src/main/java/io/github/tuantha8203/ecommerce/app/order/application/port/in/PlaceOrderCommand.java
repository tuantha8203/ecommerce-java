package io.github.tuantha8203.ecommerce.app.order.application.port.in;

import java.util.List;

/**
 * Dữ liệu vào của use case đặt hàng. Không phụ thuộc web: adapter REST đổi request thành command.
 * idempotencyKey, promoCode: null nếu client không gửi.
 */
public record PlaceOrderCommand(String customerEmail, List<Line> lines, String idempotencyKey, String promoCode) {

    public PlaceOrderCommand(String customerEmail, List<Line> lines) {
        this(customerEmail, lines, null, null);
    }

    public PlaceOrderCommand(String customerEmail, List<Line> lines, String idempotencyKey) {
        this(customerEmail, lines, idempotencyKey, null);
    }

    public record Line(Long productId, int quantity) {
    }
}