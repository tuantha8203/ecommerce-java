/**
 * Shared kernel của monolith. P40: lỗi chung và Problem Details đã sang module Maven common
 * (dùng chung với catalog-service); ở đây chỉ còn cấu hình OpenAPI của monolith.
 * OPEN: mọi module được dùng mọi type bên trong, kể cả ở package con.
 * allowedDependencies rỗng: shared KHÔNG được phụ thuộc module nghiệp vụ nào, nếu không nó sẽ kéo mọi thứ vào vòng.
 */
@ApplicationModule(
        displayName = "Shared kernel",
        type = ApplicationModule.Type.OPEN,
        allowedDependencies = {})
package io.github.tuantha8203.ecommerce.app.shared;

import org.springframework.modulith.ApplicationModule;
