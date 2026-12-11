package io.github.tuantha8203.ecommerce.app.order.application.promotion;

import io.github.tuantha8203.ecommerce.app.order.domain.Promotion;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * Gom mọi Promotion Spring tìm thấy thành Map mã → strategy. Hai khuyến mãi trùng mã → app không khởi động.
 */
@Component
public class PromotionCatalog {

    private final Map<String, Promotion> byCode;

    public PromotionCatalog(List<Promotion> promotions) {
        this.byCode = promotions.stream()
                .collect(Collectors.toUnmodifiableMap(
                        promotion -> normalize(promotion.code()), Function.identity(), (first, second) -> {
                            throw new IllegalStateException("Hai khuyến mãi trùng mã " + first.code());
                        }));
    }

    public Optional<Promotion> find(String code) {
        return Optional.ofNullable(byCode.get(normalize(code)));
    }

    private static String normalize(String code) {
        return code.trim().toUpperCase(Locale.ROOT);
    }
}
