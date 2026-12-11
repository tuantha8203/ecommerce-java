package io.github.tuantha8203.ecommerce.app.order.adapter.in.web;

import io.github.tuantha8203.ecommerce.app.order.domain.Order;
import io.github.tuantha8203.ecommerce.app.order.domain.OrderLine;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.util.List;

/**
 * Money được trải phẳng thành số + mã tiền tệ: client không cần biết value object của domain.
 */
@Schema(description = "Một đơn hàng")
public record OrderResponse(
        Long id,
        String customerEmail,

        @Schema(description = "PENDING, PAID, SHIPPED, DELIVERED hoặc CANCELLED", example = "PENDING")
        String status,

        @Schema(description = "Tổng các dòng, trước giảm giá")
        BigDecimal subtotal,

        BigDecimal discount,

        @Schema(description = "Mã khuyến mãi đã áp; null nếu không có")
        String promoCode,

        @Schema(description = "Số phải trả = subtotal − discount")
        BigDecimal total,

        @Schema(description = "Mã tiền tệ ISO 4217, áp dụng cho mọi số tiền trong đơn", example = "VND")
        String currency,

        List<Item> items) {

    @Schema(name = "OrderItem", description = "Một dòng hàng, giá là giá tại lúc đặt")
    public record Item(Long productId, String sku, BigDecimal unitPrice, int quantity, BigDecimal lineTotal) {

        static Item from(OrderLine line) {
            return new Item(
                    line.productId(),
                    line.sku(),
                    line.unitPrice().amount(),
                    line.quantity(),
                    line.lineTotal().amount());
        }
    }

    static OrderResponse from(Order order) {
        return new OrderResponse(
                order.id(),
                order.customerEmail(),
                order.status().name(),
                order.subtotal().amount(),
                order.discount().amount(),
                order.promoCode(),
                order.total().amount(),
                order.currency().getCurrencyCode(),
                order.lines().stream().map(Item::from).toList());
    }
}
