/**
 * Shared kernel: lỗi chung (shared.error) và mô hình Problem Details cho OpenAPI (shared.web).
 * OPEN: mọi module được dùng mọi type bên trong, kể cả ở package con.
 * allowedDependencies rỗng: shared KHÔNG được phụ thuộc module nghiệp vụ nào, nếu không nó sẽ kéo mọi thứ vào vòng.
 */
@ApplicationModule(
        displayName = "Shared kernel",
        type = ApplicationModule.Type.OPEN,
        allowedDependencies = {})
package io.github.tuantha8203.ecommerce.app.shared;

import org.springframework.modulith.ApplicationModule;
