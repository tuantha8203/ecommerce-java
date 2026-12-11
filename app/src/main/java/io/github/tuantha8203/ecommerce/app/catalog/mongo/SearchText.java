package io.github.tuantha8203.ecommerce.app.catalog.mongo;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Chuẩn hoá để tìm kiếm tiếng Việt: chữ thường, bỏ dấu, đ → d, gộp khoảng trắng.
 * "Điện Thoại  X1" → "dien thoai x1"
 * NFD tách "ệ" thành "e" + dấu mũ + dấu nặng (dấu kết hợp, \p{M}) rồi xoá dấu.
 * "đ" KHÔNG tách được: Unicode coi nó là một chữ cái riêng, nên phải thay tay.
 */
public final class SearchText {

    private static final Pattern COMBINING_MARKS = Pattern.compile("\\p{M}+");
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");

    private SearchText() {}

    public static String normalize(String text) {
        if (text == null) {
            return null;
        }
        String lower = text.toLowerCase(Locale.ROOT).replace('đ', 'd');
        String withoutMarks = COMBINING_MARKS
                .matcher(Normalizer.normalize(lower, Normalizer.Form.NFD))
                .replaceAll("");
        return WHITESPACE.matcher(withoutMarks).replaceAll(" ").strip();
    }
}
