package io.github.tuantha8203.ecommerce.app.shipping;

import java.math.BigDecimal;
import java.time.Duration;
import org.springframework.stereotype.Component;

/**
 * Rẻ nhất nhưng API rất chậm (1,2 giây): khi hỏi song song với timeout 500 ms thì luôn bị bỏ qua.
 */
@Component
class SlowPostCarrier implements Carrier {

    @Override
    public String code() {
        return "SLOW_POST";
    }

    @Override
    public CarrierQuote quote(ShipmentRequest request) {
        SimulatedNetwork.call(Duration.ofMillis(1_200));
        return new CarrierQuote(code(), BigDecimal.valueOf(12_000L + request.weightGrams() / 100 * 500L), 5);
    }
}
