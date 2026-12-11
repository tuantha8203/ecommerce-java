package io.github.tuantha8203.ecommerce.app.catalog;

/**
 * P41: catalog-service không trả lời được (chậm quá timeout, không kết nối được, hoặc trả 5xx).
 * Thuộc API công khai của module catalog vì nó đi qua ProductLookup tới module gọi (cart, order).
 * Message an toàn để đưa cho client: không chứa host, port hay stack trace của catalog-service.
 */
public class CatalogUnavailableException extends RuntimeException {

    public enum Reason {
        /** Kết nối hoặc chờ response quá thời hạn (spring.http.serviceclient.catalog.*-timeout). */
        TIMEOUT,
        /** Không kết nối được: service tắt, sai địa chỉ, kết nối bị reset. */
        UNREACHABLE,
        /** catalog-service trả 5xx. */
        UPSTREAM_ERROR
    }

    private final Reason reason;

    public CatalogUnavailableException(Reason reason, Throwable cause) {
        super(messageFor(reason), cause);
        this.reason = reason;
    }

    public Reason reason() {
        return reason;
    }

    private static String messageFor(Reason reason) {
        return switch (reason) {
            case TIMEOUT -> "Dịch vụ sản phẩm không phản hồi kịp. Vui lòng thử lại sau.";
            case UNREACHABLE -> "Không kết nối được tới dịch vụ sản phẩm. Vui lòng thử lại sau.";
            case UPSTREAM_ERROR -> "Dịch vụ sản phẩm đang gặp lỗi. Vui lòng thử lại sau.";
        };
    }
}
