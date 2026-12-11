package io.github.tuantha8203.ecommerce.app.order.application;

public class UnknownPromotionException extends RuntimeException {

    public UnknownPromotionException(String code) {
        super("Mã khuyến mãi " + code + " không tồn tại");
    }
}
