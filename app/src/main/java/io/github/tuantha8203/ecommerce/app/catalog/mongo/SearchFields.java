package io.github.tuantha8203.ecommerce.app.catalog.mongo;

/**
 * Bản đã chuẩn hoá của tên và mô tả, chỉ để text index dùng. Không đưa ra API.
 */
public record SearchFields(String name, String description) {

    static SearchFields of(String name, String description) {
        return new SearchFields(SearchText.normalize(name), SearchText.normalize(description));
    }
}
