package io.github.tuantha8203.ecommerce.app.order;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.util.List;

@Schema(description = "Một đơn hàng")
public record OrderResponse(Long id, String customerEmail, BigDecimal total, List<Item> items) {

    @Schema(name = "OrderItem", description = "Một dòng hàng, giá là giá tại lúc đặt")
    public record Item(Long productId, String sku, BigDecimal unitPrice, int quantity, BigDecimal lineTotal) {

        static Item from(OrderItem item) {
            return new Item(item.getProductId(), item.getSku(), item.getUnitPrice(), item.getQuantity(), item.lineTotal());
        }
    }

    static OrderResponse from(Order order, List<OrderItem> items) {
        return new OrderResponse(order.getId(), order.getCustomerEmail(), order.getTotalAmount(), items.stream().map(Item::from).toList());
    }
}