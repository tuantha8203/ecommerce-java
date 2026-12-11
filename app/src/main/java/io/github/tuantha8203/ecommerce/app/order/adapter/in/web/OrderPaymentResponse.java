package io.github.tuantha8203.ecommerce.app.order.adapter.in.web;

import io.github.tuantha8203.ecommerce.app.order.application.port.in.PayOrderResult;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Kết quả thanh toán: đơn sau khi thanh toán và biên lai")
public record OrderPaymentResponse(OrderResponse order, Payment payment) {

    @Schema(name = "PaymentReceipt")
    public record Payment(
            Long id,
            String method,

            @Schema(description = "CAPTURED hoặc PENDING_COLLECTION (COD)")
            String status,

            String message) {}

    static OrderPaymentResponse from(PayOrderResult result) {
        return new OrderPaymentResponse(
                OrderResponse.from(result.order()),
                new Payment(result.paymentId(), result.paymentMethod(), result.paymentStatus(), result.message()));
    }
}
