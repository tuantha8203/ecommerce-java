package io.github.tuantha8203.ecommerce.app.cart;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.stereotype.Service;

@Service
public class CartPricingService {

    static final BigDecimal FREE_SHIPPING_THRESHOLD = new BigDecimal("500000");
    static final BigDecimal SHIPPING_FEE = new BigDecimal("30000");

    private final ProductPriceRepository priceRepository;

    public CartPricingService(ProductPriceRepository priceRepository) {
        this.priceRepository = priceRepository;
    }

    public CartTotal calculate(List<CartItem> items) {
        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException("cart must not be empty");
        }
        BigDecimal subtotal = items.stream().map(item -> unitPriceOf(item.sku()).multiply(BigDecimal.valueOf(item.quantity()))).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal shippingFee = subtotal.compareTo(FREE_SHIPPING_THRESHOLD) >= 0 ? BigDecimal.ZERO : SHIPPING_FEE;
        return new CartTotal(subtotal, shippingFee, subtotal.add(shippingFee));
    }

    private BigDecimal unitPriceOf(String sku) {
        return priceRepository.findUnitPrice(sku).orElseThrow(() -> new ProductNotFoundException(sku));
    }
}