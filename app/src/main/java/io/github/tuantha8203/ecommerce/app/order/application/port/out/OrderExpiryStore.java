package io.github.tuantha8203.ecommerce.app.order.application.port.out;

import java.time.Instant;
import java.util.List;

/**
 * Port ra riêng cho job nhả hàng (P33). Tách khỏi OrderRepository: interface nhỏ, bản giả trong test cũ không phải sửa.
 */
public interface OrderExpiryStore {

    /**
     * Id các đơn PENDING tạo trước cutoff và CHƯA bị đánh dấu huỷ-tự-động-thất-bại, cũ nhất trước, tối đa limit.
     */
    List<Long> findExpirable(Instant cutoff, int limit);

    /**
     * Đánh dấu đơn không huỷ tự động được: các lượt sau bỏ qua nó. Không làm gì nếu đơn đã rời PENDING
     * (ví dụ nơi khác vừa huỷ xong): không gắn nhãn lỗi cho đơn thật ra đã ổn.
     */
    void markExpiryFailed(Long orderId, String reason, Instant at);
}
