package io.github.tuantha8203.ecommerce.app.order.application.port.in;

/**
 * Huỷ các đơn PENDING giữ hàng quá hạn và trả hàng về kho. KHÔNG tự khoá: ai gọi (job) phải lo chuyện nhiều instance.
 * Vẫn an toàn khi lỡ chạy trùng: mỗi đơn huỷ trong transaction riêng, có @Version.
 */
public interface ReleaseExpiredOrdersUseCase {

    ReleaseResult releaseExpired();

    /**
     * found: số đơn quá hạn tìm thấy; cancelled: đã huỷ;
     * skipped: bỏ qua, lượt sau thử lại (nơi khác vừa xử lý, hoặc lỗi tạm thời);
     * failed: lỗi không tự khỏi, đã đánh dấu, các lượt sau KHÔNG thử lại nữa.
     */
    record ReleaseResult(int found, int cancelled, int skipped, int failed) {
    }
}