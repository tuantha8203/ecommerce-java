package io.github.tuantha8203.ecommerce.app.order.application.port.in;

import java.util.List;

/**
 * Dữ liệu vào của use case đặt hàng. Không phụ thuộc web: adapter REST đổi request thành command.
 * idempotencyKey: null nếu client không gửi (hành vi như trước P28).
 */
public record PlaceOrderCommand(String customerEmail, List<Line> lines, String idempotencyKey) {

    public PlaceOrderCommand(String customerEmail, List<Line> lines) {
        this(customerEmail, lines, null);
    }

    public record Line(Long productId, int quantity) {
    }
}