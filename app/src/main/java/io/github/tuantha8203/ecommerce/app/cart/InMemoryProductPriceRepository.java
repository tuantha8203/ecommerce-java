package io.github.tuantha8203.ecommerce.app.cart;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Repository;

/**
 * Cài đặt tạm để app khởi động được. P11 sẽ thay bằng PostgreSQL.
 */
@Repository
public class InMemoryProductPriceRepository implements ProductPriceRepository {

    private final Map<String, BigDecimal> prices = Map.of("AO-THUN-001", new BigDecimal("150000"), "QUAN-JEAN-001", new BigDecimal("350000"));

    @Override
    public Optional<BigDecimal> findUnitPrice(String sku) {
        return Optional.ofNullable(prices.get(sku));
    }
}