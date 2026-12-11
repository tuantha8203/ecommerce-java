package io.github.tuantha8203.ecommerce.app.order;

import io.github.tuantha8203.ecommerce.app.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.springframework.test.context.TestPropertySource;

/**
 * Chạy lại MỌI test của OrderStockConcurrencyTest với optimistic locking (P26).
 * Mặc định là pessimistic (ADR-003); chế độ optimistic vẫn phải đúng nếu được bật.
 * Thuộc tính khác → Spring tạo một application context riêng (thêm một bộ container).
 */
@IntegrationTest
@TestPropertySource(properties = "inventory.locking=optimistic")
@DisplayName("Giữ hàng bằng optimistic locking khi đặt hàng đồng thời")
class OptimisticOrderStockConcurrencyTest extends OrderStockConcurrencyTest {}
