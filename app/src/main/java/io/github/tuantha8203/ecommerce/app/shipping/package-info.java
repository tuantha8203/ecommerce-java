/**
 * Module Shipping (P32): hỏi phí vận chuyển từ nhiều hãng SONG SONG, mỗi lời gọi một virtual thread.
 * Các hãng là giả lập (độ trễ bằng Thread.sleep, thay cho lời gọi HTTP thật).
 */
@ApplicationModule(
        displayName = "Shipping",
        allowedDependencies = {})
package io.github.tuantha8203.ecommerce.app.shipping;

import org.springframework.modulith.ApplicationModule;
