package io.github.tuantha8203.ecommerce.app.catalog;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.Map;

@Schema(
        description =
                "Cách upload: gửi file bằng `method` tới `uploadUrl`, kèm ĐÚNG các `headers`, trước `expiresAt`; rồi"
                        + " xác nhận bằng `key`")
public record ImageUploadResponse(
        String key, String uploadUrl, String method, Map<String, String> headers, Instant expiresAt) {}
