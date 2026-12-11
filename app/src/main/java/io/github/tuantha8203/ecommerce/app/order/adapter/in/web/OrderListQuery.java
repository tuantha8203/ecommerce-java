package io.github.tuantha8203.ecommerce.app.order.adapter.in.web;

import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record OrderListQuery(
        @Parameter(
                description =
                        "CHỈ dành cho ADMIN xem đơn của một khách. Khách hàng bỏ trống: luôn là đơn của chính mình.",
                example = "khach@example.com")
        @Email
        String customerEmail,

        @Parameter(description = "Số đơn gần nhất, 1–100", example = "20") @Min(1) @Max(100)
        Integer size) {

    int sizeOrDefault() {
        return size == null ? 20 : size;
    }
}
