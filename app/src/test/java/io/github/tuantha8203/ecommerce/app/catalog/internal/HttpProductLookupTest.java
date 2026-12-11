package io.github.tuantha8203.ecommerce.app.catalog.internal;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.anyUrl;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.havingExactly;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.serverError;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.github.tomakehurst.wiremock.http.Fault;
import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import io.github.tuantha8203.ecommerce.app.catalog.CatalogUnavailableException;
import io.github.tuantha8203.ecommerce.app.catalog.CatalogUnavailableException.Reason;
import io.github.tuantha8203.ecommerce.app.catalog.ProductLookup;
import io.github.tuantha8203.ecommerce.app.catalog.ProductSummary;
import java.io.IOException;
import java.net.ServerSocket;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.stream.LongStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.http.client.autoconfigure.HttpClientAutoConfiguration;
import org.springframework.boot.http.client.autoconfigure.imperative.ImperativeHttpClientAutoConfiguration;
import org.springframework.boot.http.client.autoconfigure.service.HttpServiceClientPropertiesAutoConfiguration;
import org.springframework.boot.restclient.autoconfigure.RestClientAutoConfiguration;
import org.springframework.boot.restclient.autoconfigure.service.HttpServiceClientAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/**
 * P41: HttpProductLookup gọi HTTP THẬT tới WireMock (đóng vai catalog-service), cấu hình giống production:
 * HTTP interface + nhóm "catalog" + timeout lấy từ spring.http.serviceclient.catalog.*.
 * ApplicationContextRunner chỉ dựng các bean cần thiết: không cần PostgreSQL, Redis hay Keycloak.
 */
class HttpProductLookupTest {

    private static final String PATH = "/api/v1/products/summaries";

    @RegisterExtension
    static WireMockExtension catalog = WireMockExtension.newInstance()
            .options(wireMockConfig().dynamicPort())
            .build();

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(
                    HttpClientAutoConfiguration.class,
                    ImperativeHttpClientAutoConfiguration.class,
                    HttpServiceClientPropertiesAutoConfiguration.class,
                    RestClientAutoConfiguration.class,
                    HttpServiceClientAutoConfiguration.class))
            .withUserConfiguration(CatalogClientConfig.class, HttpProductLookup.class);

    /** Timeout ngắn hơn production (2s) để test nhanh; cơ chế giống hệt. */
    private ApplicationContextRunner runnerFor(String baseUrl) {
        return runner.withPropertyValues(
                "spring.http.serviceclient.catalog.base-url=" + baseUrl,
                "spring.http.serviceclient.catalog.connect-timeout=500ms",
                "spring.http.serviceclient.catalog.read-timeout=500ms");
    }

    @Test
    void returnsSummariesFoundByCatalog() {
        catalog.stubFor(get(urlPathEqualTo(PATH)).willReturn(okJson("""
                [{"id": 1, "sku": "SKU-1", "name": "Ao thun", "price": 199000.00}]
                """)));

        runnerFor(catalog.baseUrl()).run(context -> {
            Map<Long, ProductSummary> found =
                    context.getBean(ProductLookup.class).findAllById(List.of(1L, 2L));

            assertThat(found).containsOnlyKeys(1L);
            assertThat(found.get(1L).price()).isEqualByComparingTo("199000.00");
        });
        catalog.verify(getRequestedFor(urlPathEqualTo(PATH)).withQueryParam("ids", havingExactly("1", "2")));
    }

    @Test
    void splitsIdsIntoBatchesOfOneHundred() {
        catalog.stubFor(get(urlPathEqualTo(PATH)).willReturn(okJson("[]")));
        List<Long> ids = LongStream.rangeClosed(1, 150).boxed().toList();

        runnerFor(catalog.baseUrl())
                .run(context -> context.getBean(ProductLookup.class).findAllById(ids));

        catalog.verify(2, getRequestedFor(urlPathEqualTo(PATH)));
    }

    @Test
    void emptyIdsDoNotCallCatalog() {
        runnerFor(catalog.baseUrl())
                .run(context -> assertThat(context.getBean(ProductLookup.class).findAllById(List.of()))
                        .isEmpty());

        catalog.verify(0, getRequestedFor(anyUrl()));
    }

    @Test
    void slowCatalogFailsWithTimeoutInsteadOfHanging() {
        catalog.stubFor(get(urlPathEqualTo(PATH)).willReturn(okJson("[]").withFixedDelay(3_000)));

        runnerFor(catalog.baseUrl()).run(context -> {
            ProductLookup lookup = context.getBean(ProductLookup.class);
            long start = System.nanoTime();

            assertThatThrownBy(() -> lookup.findAllById(List.of(1L)))
                    .isInstanceOfSatisfying(
                            CatalogUnavailableException.class,
                            ex -> assertThat(ex.reason()).isEqualTo(Reason.TIMEOUT));
            // read-timeout 500ms: phải bỏ cuộc sớm, không chờ đủ 3s của catalog chậm
            assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(Duration.ofSeconds(2));
        });
    }

    @Test
    void catalogDownIsReportedAsUnreachable() throws IOException {
        int closedPort;
        try (ServerSocket socket = new ServerSocket(0)) {
            closedPort = socket.getLocalPort(); // lấy một port trống rồi đóng: không ai nghe ở đó
        }

        runnerFor("http://127.0.0.1:" + closedPort)
                .run(context -> assertThatThrownBy(
                                () -> context.getBean(ProductLookup.class).findAllById(List.of(1L)))
                        .isInstanceOfSatisfying(
                                CatalogUnavailableException.class,
                                ex -> assertThat(ex.reason()).isEqualTo(Reason.UNREACHABLE)));
    }

    @Test
    void connectionResetIsReportedAsUnreachable() {
        catalog.stubFor(get(urlPathEqualTo(PATH)).willReturn(aResponse().withFault(Fault.CONNECTION_RESET_BY_PEER)));

        runnerFor(catalog.baseUrl())
                .run(context -> assertThatThrownBy(
                                () -> context.getBean(ProductLookup.class).findAllById(List.of(1L)))
                        .isInstanceOfSatisfying(
                                CatalogUnavailableException.class,
                                ex -> assertThat(ex.reason()).isEqualTo(Reason.UNREACHABLE)));
    }

    @Test
    void catalogServerErrorIsReportedAsUpstreamError() {
        catalog.stubFor(get(urlPathEqualTo(PATH)).willReturn(serverError()));

        runnerFor(catalog.baseUrl())
                .run(context -> assertThatThrownBy(
                                () -> context.getBean(ProductLookup.class).findAllById(List.of(1L)))
                        .isInstanceOfSatisfying(
                                CatalogUnavailableException.class,
                                ex -> assertThat(ex.reason()).isEqualTo(Reason.UPSTREAM_ERROR)));
    }
}
