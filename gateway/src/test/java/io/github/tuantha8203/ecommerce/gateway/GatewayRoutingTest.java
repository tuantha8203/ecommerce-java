package io.github.tuantha8203.ecommerce.gateway;

import static com.github.tomakehurst.wiremock.client.WireMock.anyRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.anyUrl;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;

import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.time.Instant;
import java.util.Date;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

/**
 * P42: gateway thật (cổng ngẫu nhiên) trước 3 WireMock đóng vai catalog-service, monolith và Keycloak (chỉ phát JWKS).
 * JWT được ký thật bằng khoá RSA sinh trong test: kiểm được token hết hạn, sai audience, và token có được
 * chuyển tiếp nguyên vẹn sang service phía sau hay không.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(RedisTestConfiguration.class)
class GatewayRoutingTest {

    private static final String ISSUER = "http://localhost:8180/realms/ecommerce";
    private static final String AUDIENCE = "ecommerce-api";
    private static final RSAKey SIGNING_KEY = generateKey();

    @RegisterExtension
    static WireMockExtension catalog = WireMockExtension.newInstance()
            .options(wireMockConfig().dynamicPort())
            .build();

    @RegisterExtension
    static WireMockExtension monolith = WireMockExtension.newInstance()
            .options(wireMockConfig().dynamicPort())
            .build();

    @RegisterExtension
    static WireMockExtension keycloak = WireMockExtension.newInstance()
            .options(wireMockConfig().dynamicPort())
            .build();

    /** Trỏ route và JWKS vào WireMock. Lambda chạy lúc dựng context, khi WireMock đã có cổng. */
    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("CATALOG_PORT", catalog::getPort);
        registry.add("APP_PORT", monolith::getPort);
        registry.add("spring.security.oauth2.resourceserver.jwt.issuer-uri", () -> ISSUER);
        registry.add("spring.security.oauth2.resourceserver.jwt.jwk-set-uri", () -> keycloak.baseUrl() + "/certs");
    }

    @Value("${local.server.port}")
    int gatewayPort;

    WebTestClient client;

    @BeforeEach
    void setUp() {
        client = WebTestClient.bindToServer()
                .baseUrl("http://localhost:" + gatewayPort)
                .build();
        // WireMockExtension xoá stub sau mỗi test: đăng ký lại JWKS mỗi lần
        keycloak.stubFor(get("/certs").willReturn(okJson(new JWKSet(SIGNING_KEY.toPublicJWK()).toString())));
    }

    @Test
    void publicProductRequestIsRoutedToCatalogWithoutToken() {
        catalog.stubFor(get(urlPathEqualTo("/api/v1/products")).willReturn(okJson("{\"items\":[]}")));

        client.get()
                .uri("/api/v1/products?size=1")
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .json("{\"items\":[]}");

        catalog.verify(getRequestedFor(urlPathEqualTo("/api/v1/products")).withQueryParam("size", equalTo("1")));
    }

    @Test
    void internalSummariesEndpointIsBlockedAtGateway() {
        client.get()
                .uri("/api/v1/products/summaries?ids=1")
                .exchange()
                .expectStatus()
                .isNotFound();

        catalog.verify(0, anyRequestedFor(anyUrl()));
    }

    @Test
    void protectedRequestWithoutTokenIsRejectedAtGateway() {
        client.get().uri("/api/v1/orders").exchange().expectStatus().isUnauthorized();

        monolith.verify(0, anyRequestedFor(anyUrl()));
    }

    @Test
    void expiredTokenIsRejectedAtGateway() {
        String expired = token(AUDIENCE, Instant.now().minusSeconds(600));

        client.get()
                .uri("/api/v1/orders")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + expired)
                .exchange()
                .expectStatus()
                .isUnauthorized();

        monolith.verify(0, anyRequestedFor(anyUrl()));
    }

    @Test
    void tokenForAnotherAudienceIsRejectedAtGateway() {
        String otherAudience = token("another-api", Instant.now().plusSeconds(300));

        client.get()
                .uri("/api/v1/orders")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + otherAudience)
                .exchange()
                .expectStatus()
                .isUnauthorized();

        monolith.verify(0, anyRequestedFor(anyUrl()));
    }

    @Test
    void validTokenIsRoutedToMonolithAndForwardedUnchanged() {
        monolith.stubFor(get(urlPathEqualTo("/api/v1/orders")).willReturn(okJson("[]")));
        String valid = token(AUDIENCE, Instant.now().plusSeconds(300));

        client.get()
                .uri("/api/v1/orders")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + valid)
                .exchange()
                .expectStatus()
                .isOk();

        // Monolith vẫn tự kiểm JWT và cần token để biết ai đang gọi: gateway phải chuyển nguyên header
        monolith.verify(getRequestedFor(urlPathEqualTo("/api/v1/orders"))
                .withHeader(HttpHeaders.AUTHORIZATION, equalTo("Bearer " + valid)));
    }

    @Test
    void anonymousCartIsRoutedToMonolith() {
        monolith.stubFor(get(urlPathEqualTo("/api/v1/cart")).willReturn(okJson("{\"items\":[]}")));

        client.get().uri("/api/v1/cart").exchange().expectStatus().isOk();

        monolith.verify(getRequestedFor(urlPathEqualTo("/api/v1/cart")));
    }

    @Test
    void unknownPathIsNotFoundForAuthenticatedClient() {
        String valid = token(AUDIENCE, Instant.now().plusSeconds(300));

        client.get()
                .uri("/swagger-ui.html")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + valid)
                .exchange()
                .expectStatus()
                .isNotFound();
    }

    @Test
    void forwardedHeadersDescribeTheGatewayAndIgnoreSpoofedValues() {
        catalog.stubFor(get(urlPathEqualTo("/api/v1/products")).willReturn(okJson("{\"items\":[]}")));

        client.get()
                .uri("/api/v1/products")
                // Client tự khai X-Forwarded-Host: trusted-proxies '^$' → không tin, gateway bỏ giá trị này
                .header("X-Forwarded-Host", "evil.example")
                .exchange()
                .expectStatus()
                .isOk();

        // Catalog nhận địa chỉ client thật sự gọi (gateway), nên header Location dựng ra trỏ về gateway
        catalog.verify(getRequestedFor(urlPathEqualTo("/api/v1/products"))
                .withHeader("X-Forwarded-Host", equalTo("localhost:" + gatewayPort))
                .withHeader("X-Forwarded-Proto", equalTo("http")));
    }

    private static String token(String audience, Instant expiresAt) {
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .issuer(ISSUER)
                .subject("test-user")
                .audience(audience)
                .issueTime(Date.from(expiresAt.minusSeconds(900)))
                .expirationTime(Date.from(expiresAt))
                .build();
        SignedJWT jwt = new SignedJWT(
                new JWSHeader.Builder(JWSAlgorithm.RS256)
                        .keyID(SIGNING_KEY.getKeyID())
                        .build(),
                claims);
        try {
            jwt.sign(new RSASSASigner(SIGNING_KEY));
        } catch (JOSEException e) {
            throw new IllegalStateException(e);
        }
        return jwt.serialize();
    }

    private static RSAKey generateKey() {
        try {
            return new RSAKeyGenerator(2048).keyID("gateway-test-key").generate();
        } catch (JOSEException e) {
            throw new IllegalStateException(e);
        }
    }
}
