package io.github.tuantha8203.ecommerce.app.order.adapter.in.web;

import io.github.tuantha8203.ecommerce.app.order.application.port.in.PlaceOrderCommand;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;

@Schema(description = "Yêu cầu đặt hàng")
public record CreateOrderRequest(
        @Schema(
                description =
                        "CHỈ dành cho ADMIN đặt hộ khách. Khách hàng bỏ trống: đơn luôn thuộc về email trong token.",
                example = "khach@example.com")
        @Email
        @Size(max = 254)
        String customerEmail,

        @Schema(description = "Các dòng hàng, tối đa 50") @NotEmpty @Size(max = 50)
        List<@Valid @NotNull Line> items,

        @Schema(description = "Mã khuyến mãi (không bắt buộc)", example = "SALE10") @Size(max = 32)
        String promoCode) {

    @Schema(name = "CreateOrderLine", description = "Một dòng hàng")
    public record Line(
            @Schema(example = "1") @NotNull Long productId,

            @Schema(example = "2") @NotNull @Positive @Max(1000)
            Integer quantity) {}

    /**
     * Adapter đổi dữ liệu của web thành dữ liệu của use case. customer: đã được OrderAccess quyết định, KHÔNG lấy thẳng từ body.
     */
    PlaceOrderCommand toCommand(String customer, String idempotencyKey) {
        return new PlaceOrderCommand(
                customer,
                items.stream()
                        .map(line -> new PlaceOrderCommand.Line(line.productId(), line.quantity()))
                        .toList(),
                idempotencyKey,
                promoCode == null || promoCode.isBlank() ? null : promoCode);
    }
}
