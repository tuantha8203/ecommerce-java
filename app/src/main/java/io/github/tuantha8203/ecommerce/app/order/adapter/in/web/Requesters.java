package io.github.tuantha8203.ecommerce.app.order.adapter.in.web;

import io.github.tuantha8203.ecommerce.app.order.application.port.in.Requester;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

/**
 * Dịch "người đăng nhập" của Spring Security thành Requester của application.
 * Email CHỈ lấy từ token đã kiểm chữ ký, KHÔNG BAO GIỜ từ body hay query: client không tự khai mình là ai được.
 */
final class Requesters {

    private Requesters() {}

    static Requester from(Authentication authentication) {
        boolean admin = authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));
        String email = authentication instanceof JwtAuthenticationToken jwt
                ? jwt.getToken().getClaimAsString("email")
                : null;
        return new Requester(authentication.getName(), email, admin);
    }
}
