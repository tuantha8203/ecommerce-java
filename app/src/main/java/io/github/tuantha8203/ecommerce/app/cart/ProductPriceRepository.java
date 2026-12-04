package io.github.tuantha8203.ecommerce.app.cart;

import java.math.BigDecimal;
import java.util.Optional;

public interface ProductPriceRepository {

    Optional<BigDecimal> findUnitPrice(String sku);
}