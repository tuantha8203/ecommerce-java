package io.github.tuantha8203.ecommerce.app.security;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * Keycloak để role trong claim "realm_access": {"roles": ["ADMIN", "offline_access", "default-roles-ecommerce", …]}.
 * Spring mặc định CHỈ đọc claim "scope" (→ SCOPE_xxx) nên không thấy role nào: phải tự ánh xạ, và thêm tiền tố ROLE_
 * để hasRole("ADMIN") khớp (bẫy 2 của P35).
 * Chỉ nhận role mà app biết: role kỹ thuật của Keycloak không thành quyền trong app.
 */
final class KeycloakRealmRoles {

    static final Set<String> APP_ROLES = Set.of("ADMIN", "CUSTOMER");

    private KeycloakRealmRoles() {}

    static Collection<GrantedAuthority> fromJwt(Jwt jwt) {
        Map<String, Object> realmAccess = jwt.getClaimAsMap("realm_access");
        if (realmAccess == null || !(realmAccess.get("roles") instanceof Collection<?> roles)) {
            return List.of();
        }
        return roles.stream()
                .map(String::valueOf)
                .filter(APP_ROLES::contains)
                .sorted()
                .<GrantedAuthority>map(role -> new SimpleGrantedAuthority("ROLE_" + role))
                .toList();
    }
}
