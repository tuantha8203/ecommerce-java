package io.github.tuantha8203.ecommerce.app.catalog.mongo;

/**
 * Bản chụp danh mục NHÚNG trong mỗi sản phẩm (extended reference):
 * đọc sản phẩm là có luôn tên danh mục, không phải tra thêm.
 * Cái giá: đổi tên danh mục phải cập nhật mọi sản phẩm chứa bản chụp này.
 */
public record CategoryRef(Long id, String slug, String name) {

    public static CategoryRef of(CategoryDocument category) {
        return new CategoryRef(category.id(), category.slug(), category.name());
    }
}
