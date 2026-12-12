package io.github.tuantha8203.ecommerce.app.messaging;

/**
 * P45: message đúng cú pháp JSON nhưng sai/thiếu dữ liệu (vd. không có eventId). Thử lại bao nhiêu lần cũng vậy
 * → KafkaErrorHandlingConfig đưa thẳng vào DLT, không retry. Khác lỗi tạm thời (database chập chờn) → retry.
 */
public class InvalidEventException extends RuntimeException {

    public InvalidEventException(String message) {
        super(message);
    }
}
