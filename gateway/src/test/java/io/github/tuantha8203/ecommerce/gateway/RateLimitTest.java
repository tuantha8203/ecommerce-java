package io.github.tuantha8203.ecommerce.gateway;

import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;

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
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * P43 DoD: vượt 20 request/giây → 429. Gateway thật + Redis thật (Testcontainers) + WireMock cho service phía sau.
 * Request bắn ĐỒNG THỜI: bắn tuần tự có thể kéo dài quá 1 giây, xô kịp nạp lại và không bao giờ cạn.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(RedisTestConfiguration.class)
class RateLimitTest {

    private static final String ISSUER = "http://localhost:8180/realms/ecommerce";
    private static final String AUDIENCE = "ecommerce-api";
    private static final RSAKey SIGNING_KEY = generateKey();
    private static final int BURST = 40;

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

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("CATALOG_PORT", catalog::getPort);
        registry.add("APP_PORT", monolith::getPort);
        registry.add("spring.security.oauth2.resourceserver.jwt.issuer-uri", () -> ISSUER);
        registry.add("spring.security.oauth2.resourceserver.jwt.jwk-set-uri", () -> keycloak.baseUrl() + "/certs");
    }

    @Value("${local.server.port}")
    int gatewayPort;

    @Autowired
    ReactiveStringRedisTemplate redis;

    WebClient client;

    @BeforeEach
    void setUp() {
        client = WebClient.create("http://localhost:" + gatewayPort);
        keycloak.stubFor(get("/certs").willReturn(okJson(new JWKSet(SIGNING_KEY.toPublicJWK()).toString())));
        catalog.stubFor(get(urlPathEqualTo("/api/v1/products")).willReturn(okJson("{\"items\":[]}")));
        monolith.stubFor(get(urlPathEqualTo("/api/v1/orders")).willReturn(okJson("[]")));
        // Xô token nằm trong Redis: xoá sạch để test này không thừa hưởng xô đã cạn của test trước
        redis.execute(connection -> connection.serverCommands().flushDb()).blockLast();
    }

    @Test
    void burstAboveTwentyFromOneClientGets429AndNeverReachesCatalog() {
        List<Integer> statuses = fire(BURST, "/api/v1/products", null);

        long ok = statuses.stream().filter(status -> status == 200).count();
        long limited = statuses.stream().filter(status -> status == 429).count();

        assertThat(ok + limited).isEqualTo(BURST);
        // Xô đầy 20 token; trong lúc bắn có thể được nạp thêm vài token (20 token/giây)
        assertThat(ok).isBetween(20L, 30L);
        assertThat(limited).isGreaterThanOrEqualTo(10L);
        // Request bị 429 dừng ở gateway: catalog chỉ nhận đúng số request được cho qua
        catalog.verify((int) ok, getRequestedFor(urlPathEqualTo("/api/v1/products")));
    }

    @Test
    void responseTellsClientItsLimit() {
        HttpHeaders headers = client.get()
                .uri("/api/v1/products")
                .exchangeToMono(response ->
                        response.releaseBody().thenReturn(response.headers().asHttpHeaders()))
                .block(Duration.ofSeconds(5));

        assertThat(headers).isNotNull();
        assertThat(headers.getFirst("X-RateLimit-Replenish-Rate")).isEqualTo("20");
        assertThat(headers.getFirst("X-RateLimit-Burst-Capacity")).isEqualTo("20");
        assertThat(headers.getFirst("X-RateLimit-Remaining")).isEqualTo("19");
    }

    @Test
    void eachUserHasTheirOwnBucket() {
        String alice = token("alice");
        String bob = token("bob");

        assertThat(fire(BURST, "/api/v1/orders", alice)).contains(429);

        // Alice hết xô; Bob và khách ẩn danh (cùng IP 127.0.0.1 với Alice) vẫn còn xô của riêng họ
        assertThat(status("/api/v1/orders", bob)).isEqualTo(200);
        assertThat(status("/api/v1/products", null)).isEqualTo(200);
    }

    @Test
    void bucketRefillsAfterOneSecond() throws InterruptedException {
        assertThat(fire(BURST, "/api/v1/products", null)).contains(429);

        Thread.sleep(1_100); // replenishRate 20 → sau 1 giây xô có lại khoảng 20 token

        assertThat(status("/api/v1/products", null)).isEqualTo(200);
    }

    private List<Integer> fire(int count, String path, String bearer) {
        return Flux.range(0, count)
                .flatMap(i -> request(path, bearer), count) // count request cùng lúc
                .collectList()
                .block(Duration.ofSeconds(10));
    }

    private int status(String path, String bearer) {
        Integer status = request(path, bearer).block(Duration.ofSeconds(5));
        return status == null ? -1 : status;
    }

    private Mono<Integer> request(String path, String bearer) {
        WebClient.RequestHeadersSpec<?> spec = client.get().uri(path);
        if (bearer != null) {
            spec = spec.header(HttpHeaders.AUTHORIZATION, "Bearer " + bearer);
        }
        return spec.exchangeToMono(response ->
                response.releaseBody().thenReturn(response.statusCode().value()));
    }

    private static String token(String subject) {
        Instant now = Instant.now();
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .issuer(ISSUER)
                .subject(subject)
                .audience(AUDIENCE)
                .issueTime(Date.from(now))
                .expirationTime(Date.from(now.plusSeconds(300)))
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
            return new RSAKeyGenerator(2048).keyID("rate-limit-test-key").generate();
        } catch (JOSEException e) {
            throw new IllegalStateException(e);
        }
    }
}
