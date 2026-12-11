package io.github.tuantha8203.ecommerce.common;

import java.text.Normalizer;
import java.util.Locale;

/**
 * Tạo slug cho URL sản phẩm, ví dụ "Áo thun nam" -> "ao-thun-nam".
 */
public final class Slugs {

    private Slugs() {}

    public static String toSlug(String input) {
        if (input == null || input.isBlank()) {
            throw new IllegalArgumentException("input must not be blank");
        }
        String withoutAccents = Normalizer.normalize(input, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replace('đ', 'd')
                .replace('Đ', 'D');
        return withoutAccents
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("(^-|-$)", "");
    }
}
