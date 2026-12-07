package io.github.tuantha8203.ecommerce.app.order.adapter.in.web;

import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

public record OrderListQuery(
        @Parameter(description = "Email khách hàng (P37 sẽ lấy từ người đăng nhập thay vì query param)", example = "khach@example.com") @NotBlank @Email String customerEmail,
        @Parameter(description = "Số đơn gần nhất, 1–100", example = "20") @Min(1) @Max(100) Integer size) {

    int sizeOrDefault() {
        return size == null ? 20 : size;
    }
}