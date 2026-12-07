package io.github.tuantha8203.ecommerce.app.order.adapter.in.web;

import io.github.tuantha8203.ecommerce.app.order.domain.Order;
import io.github.tuantha8203.ecommerce.app.order.domain.OrderLine;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.util.List;

@Schema(description = "Một đơn hàng")
public record OrderResponse(Long id, String customerEmail, BigDecimal total, List<Item> items) {

    @Schema(name = "OrderItem", description = "Một dòng hàng, giá là giá tại lúc đặt")
    public record Item(Long productId, String sku, BigDecimal unitPrice, int quantity, BigDecimal lineTotal) {

        static Item from(OrderLine line) {
            return new Item(line.productId(), line.sku(), line.unitPrice(), line.quantity(), line.lineTotal());
        }
    }

    static OrderResponse from(Order order) {
        return new OrderResponse(order.id(), order.customerEmail(), order.total(), order.lines().stream().map(Item::from).toList());
    }
}