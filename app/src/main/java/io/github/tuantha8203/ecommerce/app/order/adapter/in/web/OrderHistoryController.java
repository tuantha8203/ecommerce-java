package io.github.tuantha8203.ecommerce.app.order.adapter.in.web;

import io.github.tuantha8203.ecommerce.app.order.application.OrderHistoryView;
import io.github.tuantha8203.ecommerce.app.order.application.port.in.FindOrderHistoryUseCase;
import io.github.tuantha8203.ecommerce.app.order.application.port.in.OrderAccess;
import io.swagger.v3.oas.annotations.Operation;
import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * P49 CQRS – phía đọc: lịch sử đơn từ read model (MongoDB), KHÔNG chạm PostgreSQL. Dữ liệu có thể trễ vài trăm ms
 * so với phía ghi (eventual consistency). Phân quyền như danh sách đơn (P37): khách chỉ xem của mình, ADMIN chọn khách.
 */
@RestController
@RequestMapping("/api/v1/orders/history")
class OrderHistoryController {

    private final OrderAccess orderAccess;
    private final FindOrderHistoryUseCase history;

    OrderHistoryController(OrderAccess orderAccess, FindOrderHistoryUseCase history) {
        this.orderAccess = orderAccess;
        this.history = history;
    }

    @GetMapping
    @Operation(
            summary = "Lịch sử đơn của bạn (read model)",
            description =
                    "Mới nhất trước, kèm dòng thời gian trạng thái. Có thể trễ vài trăm ms so với GET /orders/{id}."
                            + " ADMIN xem của một khách bằng ?customerEmail=.")
    public List<OrderHistoryView> history(
            @RequestParam(required = false) String customerEmail, Authentication authentication) {
        String customer = orderAccess.customerForListing(Requesters.from(authentication), customerEmail);
        return history.historyOf(customer);
    }
}
