package io.github.tuantha8203.ecommerce.app.order.application.port.in;

import java.util.List;

/**
 * Dữ liệu vào của use case đặt hàng. Không phụ thuộc web: adapter REST đổi request thành command.
 */
public record PlaceOrderCommand(String customerEmail, List<Line> lines) {

    public record Line(Long productId, int quantity) {
    }
}