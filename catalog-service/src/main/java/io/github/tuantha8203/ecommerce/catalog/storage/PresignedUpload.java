package io.github.tuantha8203.ecommerce.catalog.storage;

import java.net.URI;
import java.time.Instant;
import java.util.Map;

/**
 * headers: những header client PHẢI gửi kèm, đúng giá trị (chúng nằm trong chữ ký).
 */
public record PresignedUpload(URI url, Map<String, String> headers, Instant expiresAt) {}
