package io.github.tuantha8203.ecommerce.app.storage.internal;

import java.net.URI;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * endpoint: chỉ đặt khi dùng LocalStack. Bỏ trống (AWS thật) → SDK tự dùng endpoint chuẩn của region.
 * accessKey/secretKey: chỉ cho LocalStack. Bỏ trống → chuỗi credentials mặc định của SDK (biến môi trường, IAM role… P85).
 */
@ConfigurationProperties("storage.s3")
public record S3StorageProperties(URI endpoint, String region, String bucket, String accessKey, String secretKey,
                                  String publicBaseUrl) {
}