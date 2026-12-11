package io.github.tuantha8203.ecommerce.common.security;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;

/**
 * Keycloak để role trong claim "realm_access": {"roles": ["ADMIN", "offline_access", "default-roles-ecommerce", …]}.
 * Spring mặc định CHỈ đọc claim "scope" (→ SCOPE_xxx) nên không thấy role nào: phải tự ánh xạ, và thêm tiền tố ROLE_
 * để hasRole("ADMIN") khớp (bẫy 2 của P35).
 * Chỉ nhận role mà app biết: role kỹ thuật của Keycloak không thành quyền trong app.
 * P40: dùng chung cho mọi service nhận JWT của Keycloak (app, catalog-service).
 */
public final class KeycloakRealmRoles {

    public static final Set<String> APP_ROLES = Set.of("ADMIN", "CUSTOMER");

    private KeycloakRealmRoles() {}

    public static Collection<GrantedAuthority> fromJwt(Jwt jwt) {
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

    /**
     * Role lấy từ realm_access.roles (Keycloak), không từ "scope". Tên người dùng lấy từ preferred_username
     * (mặc định là "sub", một UUID khó đọc trong log).
     */
    public static JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(KeycloakRealmRoles::fromJwt);
        converter.setPrincipalClaimName("preferred_username");
        return converter;
    }
}
