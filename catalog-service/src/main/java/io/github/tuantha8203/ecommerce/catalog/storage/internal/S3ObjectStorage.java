package io.github.tuantha8203.ecommerce.catalog.storage.internal;

import io.github.tuantha8203.ecommerce.catalog.storage.ObjectStorage;
import io.github.tuantha8203.ecommerce.catalog.storage.PresignedUpload;
import io.github.tuantha8203.ecommerce.catalog.storage.StoredObject;
import java.net.URI;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest;

/**
 * Ký URL là phép tính CỤC BỘ (HMAC bằng secret key), không gọi mạng: app không cần S3 "sống" để ký.
 */
@Component
class S3ObjectStorage implements ObjectStorage {

    private final S3Client s3;
    private final S3Presigner presigner;
    private final String bucket;
    private final String publicBaseUrl;

    S3ObjectStorage(S3Client s3, S3Presigner presigner, S3StorageProperties properties) {
        this.s3 = s3;
        this.presigner = presigner;
        this.bucket = properties.bucket();
        this.publicBaseUrl = properties.publicBaseUrl().replaceAll("/+$", "");
    }

    @Override
    public PresignedUpload presignUpload(String key, String contentType, long sizeBytes, Duration validFor) {
        PutObjectRequest put = PutObjectRequest.builder()
                .bucket(bucket)
                .key(key)
                .contentType(contentType)
                .contentLength(sizeBytes)
                .build();
        PresignedPutObjectRequest presigned = presigner.presignPutObject(
                request -> request.signatureDuration(validFor).putObjectRequest(put));

        Map<String, String> headers = new TreeMap<>();
        presigned.signedHeaders().forEach((name, values) -> {
            if (!name.equalsIgnoreCase("host")) { // client HTTP tự đặt Host theo URL
                headers.put(name, String.join(",", values));
            }
        });
        return new PresignedUpload(URI.create(presigned.url().toString()), headers, presigned.expiration());
    }

    @Override
    public Optional<StoredObject> head(String key) {
        try {
            HeadObjectResponse response =
                    s3.headObject(request -> request.bucket(bucket).key(key));
            return Optional.of(new StoredObject(key, response.contentType(), response.contentLength()));
        } catch (S3Exception e) {
            if (e.statusCode() == 404) {
                return Optional.empty();
            }
            throw e;
        }
    }

    @Override
    public String publicUrl(String key) {
        return publicBaseUrl + "/" + key;
    }
}
