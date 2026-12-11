/**
 * Module Cart: giỏ hàng lưu trong Redis (HASH cart:{u:sub | g:uuid}, TTL 30 ngày, gia hạn mỗi lần ghi).
 * Redis giữ dữ liệu GỐC của giỏ (không phải cache): cần AOF và chính sách eviction không xoá giỏ.
 * Chủ giỏ lấy từ JWT (đã đăng nhập) hoặc X-Cart-Id là UUID v4 (khách vãng lai), KHÔNG từ header tự khai (P38).
 * - catalog: lấy tên và giá HIỆN TẠI qua ProductLookup.
 * - shared: ResourceNotFoundException cho 404.
 */
@ApplicationModule(
        displayName = "Cart",
        allowedDependencies = {"catalog", "shared"})
package io.github.tuantha8203.ecommerce.app.cart;

import org.springframework.modulith.ApplicationModule;
