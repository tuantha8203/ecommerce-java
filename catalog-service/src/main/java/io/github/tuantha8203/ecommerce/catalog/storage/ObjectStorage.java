package io.github.tuantha8203.ecommerce.catalog.storage;

import java.time.Duration;
import java.util.Optional;

public interface ObjectStorage {

    /**
     * Ký URL cho phép client PUT đúng MỘT object: đúng key, đúng Content-Type, đúng kích thước, trong validFor.
     * Gửi khác bất cứ thứ gì đã ký → storage từ chối (403).
     */
    PresignedUpload presignUpload(String key, String contentType, long sizeBytes, Duration validFor);

    /**
     * Metadata của object đã có (HEAD, không tải nội dung); empty nếu chưa có.
     */
    Optional<StoredObject> head(String key);

    /**
     * URL để HIỂN THỊ object (P84: domain CloudFront).
     */
    String publicUrl(String key);
}
