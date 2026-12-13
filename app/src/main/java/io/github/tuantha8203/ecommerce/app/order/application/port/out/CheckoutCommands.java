package io.github.tuantha8203.ecommerce.app.order.application.port.out;

import java.util.Map;

/**
 * Port ra (P47): orchestrator gửi lệnh cho các bên tham gia saga. Cài đặt ghi vào outbox, CÙNG transaction với
 * use case: lệnh chỉ đi khi trạng thái saga đã được lưu (và không bao giờ mất).
 */
public interface CheckoutCommands {

    /** Yêu cầu inventory giữ hàng cho đơn. quantitiesByProduct: productId → số lượng. */
    void reserveStock(Long orderId, Map<Long, Integer> quantitiesByProduct);

    /** Compensation: yêu cầu inventory nhả số hàng đã giữ cho đơn (thanh toán thất bại). */
    void releaseStock(Long orderId, Map<Long, Integer> quantitiesByProduct);
}
