package io.github.tuantha8203.ecommerce.app.payment.internal;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Payments", description = "Phương thức thanh toán")
@RestController
@RequestMapping("/api/v1/payment-methods")
public class PaymentMethodController {

    private final PaymentMethodRegistry registry;

    PaymentMethodController(PaymentMethodRegistry registry) {
        this.registry = registry;
    }

    @GetMapping
    @Operation(summary = "Các phương thức thanh toán đang hỗ trợ", description = "Tự cập nhật khi thêm strategy mới.")
    public List<PaymentMethodInfo> list() {
        return registry.all().stream()
                .map(method -> new PaymentMethodInfo(method.code(), method.displayName()))
                .toList();
    }
}
