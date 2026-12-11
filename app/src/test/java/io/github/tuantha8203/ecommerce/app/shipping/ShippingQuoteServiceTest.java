package io.github.tuantha8203.ecommerce.app.shipping;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Dùng hãng giả với độ trễ đã biết. Ngưỡng thời gian để rộng: máy chậm vẫn qua, nhưng tuần tự/song song vẫn tách bạch.
 */
@DisplayName("Báo giá vận chuyển song song")
class ShippingQuoteServiceTest {

    private static final Duration TIMEOUT = Duration.ofMillis(300);
    private static final ShipmentRequest REQUEST = new ShipmentRequest(1_000);

    private ShippingQuoteService service;

    @AfterEach
    void close() {
        service.close();
    }

    @Test
    @DisplayName("song song: thời gian ≈ hãng chậm nhất, không phải tổng")
    void parallelTakesAboutTheSlowest() {
        service = new ShippingQuoteService(
                List.of(fake("A", 200, 30_000), fake("B", 200, 20_000), fake("C", 200, 25_000)), TIMEOUT);

        QuoteResult result = service.parallel(REQUEST);

        assertThat(result.elapsedMs()).isLessThan(450); // tổng là 600
        assertThat(result.quotes()).allMatch(quote -> quote.status() == QuoteOutcome.Status.OK);
        assertThat(result.cheapest().carrier()).isEqualTo("B");
    }

    @Test
    @DisplayName("tuần tự: thời gian ≈ TỔNG độ trễ")
    void sequentialTakesTheSum() {
        service = new ShippingQuoteService(
                List.of(fake("A", 200, 30_000), fake("B", 200, 20_000), fake("C", 200, 25_000)), TIMEOUT);

        assertThat(service.sequential(REQUEST).elapsedMs()).isGreaterThanOrEqualTo(600);
    }

    @Test
    @DisplayName(
            "hãng quá chậm: TIMEOUT sau 300 ms, không giữ chân cả request; rẻ nhất chọn trong các hãng kịp trả lời")
    void slowCarrierTimesOut() {
        service = new ShippingQuoteService(List.of(fake("FAST", 100, 30_000), fake("SLOW", 2_000, 10_000)), TIMEOUT);

        QuoteResult result = service.parallel(REQUEST);

        assertThat(result.elapsedMs()).isLessThan(800);
        assertThat(result.quotes())
                .filteredOn(quote -> quote.carrier().equals("SLOW"))
                .singleElement()
                .extracting(QuoteOutcome::status)
                .isEqualTo(QuoteOutcome.Status.TIMEOUT);
        assertThat(result.cheapest().carrier()).isEqualTo("FAST"); // SLOW rẻ hơn nhưng không kịp
    }

    @Test
    @DisplayName("hãng lỗi: ERROR kèm lý do, các hãng khác vẫn có giá")
    void failingCarrierIsIsolated() {
        service = new ShippingQuoteService(List.of(fake("OK", 50, 30_000), failing("BROKEN")), TIMEOUT);

        QuoteResult result = service.parallel(REQUEST);

        assertThat(result.quotes())
                .filteredOn(quote -> quote.carrier().equals("BROKEN"))
                .singleElement()
                .satisfies(quote -> {
                    assertThat(quote.status()).isEqualTo(QuoteOutcome.Status.ERROR);
                    assertThat(quote.message()).contains("503");
                });
        assertThat(result.cheapest().carrier()).isEqualTo("OK");
    }

    private static Carrier fake(String code, long latencyMillis, long fee) {
        return new Carrier() {
            @Override
            public String code() {
                return code;
            }

            @Override
            public CarrierQuote quote(ShipmentRequest request) {
                SimulatedNetwork.call(Duration.ofMillis(latencyMillis));
                return new CarrierQuote(code, BigDecimal.valueOf(fee), 2);
            }
        };
    }

    private static Carrier failing(String code) {
        return new Carrier() {
            @Override
            public String code() {
                return code;
            }

            @Override
            public CarrierQuote quote(ShipmentRequest request) {
                throw new IllegalStateException("API hãng trả 503");
            }
        };
    }
}
