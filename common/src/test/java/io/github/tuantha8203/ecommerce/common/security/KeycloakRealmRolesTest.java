package io.github.tuantha8203.ecommerce.common.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

@DisplayName("Role của Keycloak → authority của Spring")
class KeycloakRealmRolesTest {

    @Test
    @DisplayName("realm_access.roles → ROLE_…, bỏ role kỹ thuật của Keycloak")
    void mapsRealmRoles() {
        Jwt jwt = jwt(Map.of(
                "realm_access",
                Map.of("roles", List.of("offline_access", "CUSTOMER", "default-roles-ecommerce", "ADMIN"))));

        assertThat(KeycloakRealmRoles.fromJwt(jwt))
                .extracting(GrantedAuthority::getAuthority)
                .containsExactly("ROLE_ADMIN", "ROLE_CUSTOMER");
    }

    @Test
    @DisplayName("token không có realm_access: không có role nào (chứ không lỗi)")
    void noRealmAccessMeansNoRoles() {
        assertThat(KeycloakRealmRoles.fromJwt(jwt(Map.of("scope", "profile email"))))
                .isEmpty();
    }

    private static Jwt jwt(Map<String, Object> claims) {
        Jwt.Builder builder = Jwt.withTokenValue("token").header("alg", "RS256").subject("user");
        claims.forEach(builder::claim);
        return builder.build();
    }
}
