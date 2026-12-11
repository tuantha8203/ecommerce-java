package io.github.tuantha8203.ecommerce.app.order.application;

/**
 * Đã thử lại đủ số lần mà vẫn xung đột tồn kho: báo client thử lại sau.
 */
public class OrderConflictException extends RuntimeException {

    public OrderConflictException(int attempts, Throwable cause) {
        super("Tồn kho đang bị cập nhật đồng thời, đã thử %d lần. Vui lòng thử lại.".formatted(attempts), cause);
    }
}
