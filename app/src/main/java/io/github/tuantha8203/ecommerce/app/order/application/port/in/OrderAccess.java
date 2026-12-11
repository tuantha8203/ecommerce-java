package io.github.tuantha8203.ecommerce.app.order.application.port.in;

import io.github.tuantha8203.ecommerce.app.order.domain.Order;

/**
 * Port vào: ai được đụng vào đơn nào (P37, chống IDOR). Gọi TRƯỚC use case có tác dụng phụ.
 * Từ chối → OrderAccessDeniedException (403). Cần chỉ định khách mà không có → CustomerEmailRequiredException (400).
 */
public interface OrderAccess {

    /**
     * Đơn mới thuộc về ai. CUSTOMER: luôn chính họ (gửi email khác → từ chối). ADMIN: email chỉ định (đặt hộ), không có thì email của admin.
     */
    String customerForNewOrder(Requester requester, String requestedEmail);

    /**
     * Xem danh sách đơn của ai. Cùng quy tắc với đặt đơn.
     */
    String customerForListing(Requester requester, String requestedEmail);

    /**
     * Đơn có id này NẾU requester được phép: chủ đơn hoặc ADMIN. Không có đơn → 404, có nhưng không phải của bạn → 403.
     */
    Order requireAccessible(Long orderId, Requester requester);
}
