package io.github.tuantha8203.ecommerce.app.cart;

import io.github.tuantha8203.ecommerce.app.catalog.ProductLookup;
import io.github.tuantha8203.ecommerce.app.catalog.ProductSummary;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
class CartService {

    /**
     * Chủ giỏ do CartController dựng ("u:" + sub hoặc "g:" + UUID). Kiểm tra lại ở đây (phòng thủ nhiều lớp):
     * chuỗi đi thẳng vào tên key Redis, nên không bao giờ được chứa '*', khoảng trắng hay ký tự lạ.
     */
    private static final Pattern OWNER = Pattern.compile("[ug]:[A-Za-z0-9-]{1,64}");

    private static final Logger log = LoggerFactory.getLogger(CartService.class);

    private final CartRepository carts;
    private final ProductLookup products;

    CartService(CartRepository carts, ProductLookup products) {
        this.carts = carts;
        this.products = products;
    }

    /**
     * Số lượng lấy từ Redis, tên và giá lấy MỚI từ catalog (1 truy vấn cho cả giỏ).
     */
    CartView view(String customerId) {
        requireValid(customerId);
        Map<Long, Integer> quantities = carts.findAll(customerId);
        Map<Long, ProductSummary> found = quantities.isEmpty() ? Map.of() : products.findAllById(quantities.keySet());

        List<CartView.Line> lines = new ArrayList<>();
        quantities.forEach((productId, quantity) -> {
            ProductSummary product = found.get(productId);
            if (product == null) {
                // Sản phẩm đã bị xoá khỏi catalog sau khi được thêm vào giỏ: tự gỡ đi
                log.info("Gỡ sản phẩm {} không còn tồn tại khỏi giỏ {}", productId, customerId);
                carts.remove(customerId, productId);
                return;
            }
            lines.add(new CartView.Line(
                    product.id(),
                    product.sku(),
                    product.name(),
                    product.price(),
                    quantity,
                    product.price().multiply(BigDecimal.valueOf(quantity))));
        });

        BigDecimal subtotal = lines.stream().map(CartView.Line::lineTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal shippingFee = CartPricing.shippingFee(subtotal);
        int totalQuantity = lines.stream().mapToInt(CartView.Line::quantity).sum();
        return new CartView(
                customerId,
                lines,
                totalQuantity,
                subtotal,
                shippingFee,
                subtotal.add(shippingFee),
                carts.secondsToExpire(customerId));
    }

    CartView add(String customerId, Long productId, int quantity) {
        requireValid(customerId);
        requireProduct(productId);
        rejectOverLimit(carts.add(customerId, productId, quantity), productId);
        return view(customerId);
    }

    CartView setQuantity(String customerId, Long productId, int quantity) {
        requireValid(customerId);
        requireProduct(productId);
        rejectOverLimit(carts.set(customerId, productId, quantity), productId);
        return view(customerId);
    }

    CartView remove(String customerId, Long productId) {
        requireValid(customerId);
        if (!carts.remove(customerId, productId)) {
            throw new CartItemNotFoundException(productId);
        }
        return view(customerId);
    }

    void clear(String customerId) {
        requireValid(customerId);
        carts.clear(customerId);
    }

    private static void requireValid(String customerId) {
        if (customerId == null || !OWNER.matcher(customerId).matches()) {
            throw new InvalidCartIdException();
        }
    }

    private void requireProduct(Long productId) {
        if (products.findById(productId).isEmpty()) {
            throw new CartProductNotFoundException(productId);
        }
    }

    private static void rejectOverLimit(long result, Long productId) {
        if (result == CartRepository.OVER_ITEM_LIMIT) {
            throw new CartLimitExceededException("Mỗi sản phẩm tối đa %d cái trong giỏ (sản phẩm id = %d)"
                    .formatted(CartRepository.MAX_QUANTITY_PER_ITEM, productId));
        }
        if (result == CartRepository.OVER_LINE_LIMIT) {
            throw new CartLimitExceededException(
                    "Giỏ hàng tối đa %d sản phẩm khác nhau".formatted(CartRepository.MAX_LINES));
        }
    }
}
