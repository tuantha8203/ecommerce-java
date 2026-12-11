package io.github.tuantha8203.ecommerce.app.order.adapter.in.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Thanh toán đơn hàng")
public record PayOrderRequest(
        @Schema(description = "Mã phương thức, xem GET /api/v1/payment-methods", example = "FAKE_CARD")
        @NotBlank
        @Size(max = 32)
        String method,

        @Schema(description = "Token do cổng thanh toán cấp (thẻ, ví). KHÔNG gửi số thẻ.", example = "tok_ok")
        @Size(max = 64)
        String token) {

    @Override
    public String toString() {
        return "PayOrderRequest[method=%s, token=%s]".formatted(method, token == null ? null : "***");
    }
}
