package io.github.tuantha8203.ecommerce.app.order.application;

import io.github.tuantha8203.ecommerce.app.order.application.port.in.FindOrdersUseCase;
import io.github.tuantha8203.ecommerce.app.order.application.port.in.OrderAccess;
import io.github.tuantha8203.ecommerce.app.order.application.port.in.Requester;
import io.github.tuantha8203.ecommerce.app.order.domain.Order;
import org.springframework.stereotype.Service;

/**
 * Quy tắc sở hữu, viết bằng Java thuần (không Spring Security): đọc được, test được, và đổi được mà không đụng tới cấu hình bảo mật.
 * customerEmail của một đơn KHÔNG bao giờ đổi → kiểm tra rồi mới thao tác không bị lỗi "kiểm xong thì dữ liệu đã khác" (TOCTOU).
 */
@Service
class OrderAccessPolicy implements OrderAccess {

    private final FindOrdersUseCase orders;

    OrderAccessPolicy(FindOrdersUseCase orders) {
        this.orders = orders;
    }

    @Override
    public String customerForNewOrder(Requester requester, String requestedEmail) {
        return resolveCustomer(requester, requestedEmail, "đặt hàng cho");
    }

    @Override
    public String customerForListing(Requester requester, String requestedEmail) {
        return resolveCustomer(requester, requestedEmail, "xem đơn của");
    }

    @Override
    public Order requireAccessible(Long orderId, Requester requester) {
        Order order = orders.getById(orderId); // không có → 404 (OrderNotFoundException)
        if (!requester.admin() && !requester.owns(order.customerEmail())) {
            throw new OrderAccessDeniedException("Đơn hàng #" + orderId + " không thuộc về bạn");
        }
        return order;
    }

    private static String resolveCustomer(Requester requester, String requestedEmail, String action) {
        boolean specified = requestedEmail != null && !requestedEmail.isBlank();
        if (requester.admin()) {
            if (specified) {
                return requestedEmail;
            }
            if (requester.email() != null) {
                return requester.email();
            }
            throw new CustomerEmailRequiredException();
        }
        if (requester.email() == null) {
            throw new OrderAccessDeniedException("Token không có email: không xác định được bạn là khách hàng nào");
        }
        if (specified && !requester.owns(requestedEmail)) {
            throw new OrderAccessDeniedException("Không được " + action + " người khác");
        }
        return requester.email();
    }
}
