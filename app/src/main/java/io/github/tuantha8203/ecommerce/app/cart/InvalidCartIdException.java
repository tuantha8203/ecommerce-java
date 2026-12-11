package io.github.tuantha8203.ecommerce.app.cart;

class InvalidCartIdException extends RuntimeException {

    InvalidCartIdException() {
        super("Chưa đăng nhập: gửi header X-Cart-Id là một UUID v4 ngẫu nhiên (ví dụ từ crypto.randomUUID()) và giữ"
                + " nguyên cho các lần sau");
    }
}
