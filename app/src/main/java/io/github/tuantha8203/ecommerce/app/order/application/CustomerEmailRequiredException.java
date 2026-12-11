package io.github.tuantha8203.ecommerce.app.order.application;

public class CustomerEmailRequiredException extends RuntimeException {

    public CustomerEmailRequiredException() {
        super("Không xác định được khách hàng: gửi customerEmail (ADMIN đặt hộ/xem hộ) hoặc dùng token có email");
    }
}
