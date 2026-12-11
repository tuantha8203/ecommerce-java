package io.github.tuantha8203.ecommerce.common.error;

/** Lớp cha cho mọi lỗi "không tìm thấy". GlobalExceptionHandler chuyển thành 404. */
public abstract class ResourceNotFoundException extends RuntimeException {

    protected ResourceNotFoundException(String message) {
        super(message);
    }
}
