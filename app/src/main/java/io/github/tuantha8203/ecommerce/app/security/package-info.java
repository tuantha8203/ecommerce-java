/**
 * Module Security (P35–P36): filter chain, ai được gọi API nào. Chỉ biết ĐƯỜNG DẪN của module khác, không biết type nào của chúng.
 * Authentication bằng JWT do Keycloak phát (resource server); app không giữ mật khẩu nào.
 */
@ApplicationModule(
        displayName = "Security",
        allowedDependencies = {})
package io.github.tuantha8203.ecommerce.app.security;

import org.springframework.modulith.ApplicationModule;
