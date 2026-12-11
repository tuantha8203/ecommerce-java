package io.github.tuantha8203.ecommerce.catalog;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import java.security.interfaces.RSAPublicKey;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/**
 * "Keycloak giả" cho test: ký token RS256 có cùng các claim mà Keycloak thật phát ra.
 * Khoá sinh mỗi lần chạy test, chỉ nằm trong bộ nhớ: không có secret nào trong repo.
 */
public final class TestJwts {

    public static final String ISSUER = "http://test-keycloak/realms/ecommerce";
    public static final String AUDIENCE = "ecommerce-api";

    private static final RSAKey KEY = generate("test-key");
    private static final RSAKey FOREIGN_KEY = generate("foreign-key"); // "kẻ giả mạo": ký bằng khoá app không tin
    private static final JwtEncoder ENCODER = encoder(KEY);
    private static final JwtEncoder FOREIGN_ENCODER = encoder(FOREIGN_KEY);

    private TestJwts() {}

    public static String admin() {
        return token("admin", "ADMIN", "CUSTOMER").build();
    }

    public static String customer() {
        return token("customer", "CUSTOMER").build();
    }

    public static Builder token(String username, String... realmRoles) {
        return new Builder(username, List.of(realmRoles));
    }

    static RSAPublicKey publicKey() {
        try {
            return KEY.toRSAPublicKey();
        } catch (JOSEException e) {
            throw new IllegalStateException(e);
        }
    }

    public static final class Builder {

        private final String username;
        private final List<String> roles;
        private String issuer = ISSUER;
        private String audience = AUDIENCE;
        private Instant expiresAt = Instant.now().plus(Duration.ofMinutes(5));
        private boolean foreign;

        private Builder(String username, List<String> roles) {
            this.username = username;
            this.roles = roles;
        }

        public Builder expiresAt(Instant expiresAt) {
            this.expiresAt = expiresAt;
            return this;
        }

        public Builder issuer(String issuer) {
            this.issuer = issuer;
            return this;
        }

        public Builder audience(String audience) {
            this.audience = audience;
            return this;
        }

        public Builder signedWithForeignKey() {
            this.foreign = true;
            return this;
        }

        public String build() {
            JwtClaimsSet claims = JwtClaimsSet.builder()
                    .issuer(issuer)
                    .audience(List.of(audience))
                    .subject(UUID.nameUUIDFromBytes(username.getBytes()).toString())
                    .claim("preferred_username", username)
                    .claim("email", username + "@ecommerce.local")
                    .claim("realm_access", Map.of("roles", roles))
                    .issuedAt(expiresAt.minus(Duration.ofMinutes(5)))
                    .expiresAt(expiresAt)
                    .build();
            RSAKey key = foreign ? FOREIGN_KEY : KEY;
            JwsHeader header = JwsHeader.with(SignatureAlgorithm.RS256)
                    .keyId(key.getKeyID())
                    .build();
            return (foreign ? FOREIGN_ENCODER : ENCODER)
                    .encode(JwtEncoderParameters.from(header, claims))
                    .getTokenValue();
        }
    }

    private static RSAKey generate(String keyId) {
        try {
            return new RSAKeyGenerator(2048).keyID(keyId).generate();
        } catch (JOSEException e) {
            throw new IllegalStateException(e);
        }
    }

    private static JwtEncoder encoder(RSAKey key) {
        return new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(key)));
    }
}
