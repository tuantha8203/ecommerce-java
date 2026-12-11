package io.github.tuantha8203.ecommerce.catalog;

class TooManyImagesException extends RuntimeException {

    TooManyImagesException(Long productId, int max) {
        super("Sản phẩm #" + productId + " đã có đủ " + max + " ảnh");
    }
}
