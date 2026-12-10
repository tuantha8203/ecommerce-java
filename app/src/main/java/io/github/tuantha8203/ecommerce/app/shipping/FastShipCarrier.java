package io.github.tuantha8203.ecommerce.app.shipping;

import java.math.BigDecimal;
import java.time.Duration;

import org.springframework.stereotype.Component;

/**
 * Nhanh, giá trung bình.
 */
@Component
class FastShipCarrier implements Carrier {

    @Override
    public String code() {
        return "FAST_SHIP";
    }

    @Override
    public CarrierQuote quote(ShipmentRequest request) {
        SimulatedNetwork.call(Duration.ofMillis(300));
        return new CarrierQuote(code(), BigDecimal.valueOf(20_000L + request.weightGrams() / 100 * 1_000L), 1);
    }
}