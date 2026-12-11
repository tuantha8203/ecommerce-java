/**
 * Module Security (P35): filter chain, ai được gọi API nào. Chỉ biết ĐƯỜNG DẪN của module khác, không biết type nào của chúng.
 * P36: đổi "cách biết bạn là ai" (HTTP Basic → JWT của Keycloak); luật phân quyền giữ nguyên.
 */
@ApplicationModule(displayName = "Security", allowedDependencies = {})
package io.github.tuantha8203.ecommerce.app.security;

import org.springframework.modulith.ApplicationModule;