package io.github.tuantha8203.ecommerce.app.shipping;

import java.math.BigDecimal;
import java.time.Duration;

import org.springframework.stereotype.Component;

/**
 * Trả lời nhanh, giá rẻ, giao chậm.
 */
@Component
class EcoShipCarrier implements Carrier {

    @Override
    public String code() {
        return "ECO_SHIP";
    }

    @Override
    public CarrierQuote quote(ShipmentRequest request) {
        SimulatedNetwork.call(Duration.ofMillis(150));
        return new CarrierQuote(code(), BigDecimal.valueOf(15_000L + request.weightGrams() / 100 * 800L), 3);
    }
}