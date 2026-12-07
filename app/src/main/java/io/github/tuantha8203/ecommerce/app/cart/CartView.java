package io.github.tuantha8203.ecommerce.app.cart;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.util.List;

@Schema(description = "Giỏ hàng. Giá là giá HIỆN TẠI của sản phẩm, không phải giá lúc thêm vào giỏ")
public record CartView(String customerId, List<Line> items, int totalQuantity, BigDecimal subtotal,
                       @Schema(description = "Miễn phí từ 500000, dưới mức đó 30000; giỏ rỗng là 0") BigDecimal shippingFee,
                       BigDecimal total,
                       @Schema(description = "Số giây đến khi giỏ tự hết hạn; null nếu giỏ rỗng") Long expiresInSeconds) {

    @Schema(name = "CartLine")
    public record Line(Long productId, String sku, String name, BigDecimal unitPrice, int quantity,
                       BigDecimal lineTotal) {
    }
}