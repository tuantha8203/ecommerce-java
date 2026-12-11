package io.github.tuantha8203.ecommerce.app.catalog;

import io.github.tuantha8203.ecommerce.app.catalog.mongo.ProductDocument;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.ProductImage;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.ProductImageStore;
import io.github.tuantha8203.ecommerce.app.storage.ObjectStorage;
import io.github.tuantha8203.ecommerce.app.storage.PresignedUpload;
import io.github.tuantha8203.ecommerce.app.storage.StoredObject;
import java.time.Clock;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.unit.DataSize;

/**
 * Hai bước, KHÔNG BAO GIỜ nhận bytes ảnh:
 * 1) prepareUpload: kiểm tra yêu cầu, sinh key do SERVER chọn, ký URL PUT có hạn.
 * 2) confirm: KHÔNG tin client — HEAD object trên S3 để xem có thật, đúng loại, đúng cỡ — rồi mới lưu con trỏ vào Mongo.
 */
@Service
class ProductImageService {

    /**
     * Loại ảnh cho phép → đuôi file. Key do server đặt: client không chọn được tên/đường dẫn trên bucket.
     */
    static final Map<String, String> EXTENSIONS = Map.of("image/jpeg", "jpg", "image/png", "png", "image/webp", "webp");

    private final ProductService products;
    private final ProductImageStore images;
    private final ObjectStorage storage;
    private final ProductCache cache;
    private final Clock clock;
    private final DataSize maxSize;
    private final int maxPerProduct;
    private final Duration uploadUrlTtl;

    ProductImageService(
            ProductService products,
            ProductImageStore images,
            ObjectStorage storage,
            ProductCache cache,
            Clock clock,
            @Value("${catalog.images.max-size:5MB}") DataSize maxSize,
            @Value("${catalog.images.max-per-product:10}") int maxPerProduct,
            @Value("${catalog.images.upload-url-ttl:5m}") Duration uploadUrlTtl) {
        this.products = products;
        this.images = images;
        this.storage = storage;
        this.cache = cache;
        this.clock = clock;
        this.maxSize = maxSize;
        this.maxPerProduct = maxPerProduct;
        this.uploadUrlTtl = uploadUrlTtl;
    }

    ImageUploadResponse prepareUpload(Long productId, ImageUploadRequest request) {
        products.getById(productId); // 404 nếu không có sản phẩm
        String contentType = normalize(request.contentType());
        String extension = EXTENSIONS.get(contentType);
        if (extension == null) {
            throw new InvalidImageException("Chỉ nhận "
                    + String.join(", ", EXTENSIONS.keySet().stream().sorted().toList()) + ", không nhận "
                    + request.contentType());
        }
        if (request.sizeBytes() > maxSize.toBytes()) {
            throw new InvalidImageException(
                    "Ảnh tối đa " + maxSize.toMegabytes() + " MB, file này " + request.sizeBytes() + " byte");
        }
        String key = keyPrefix(productId) + UUID.randomUUID() + "." + extension;
        PresignedUpload upload = storage.presignUpload(key, contentType, request.sizeBytes(), uploadUrlTtl);
        return new ImageUploadResponse(key, upload.url().toString(), "PUT", upload.headers(), upload.expiresAt());
    }

    ProductResponse confirm(Long productId, String key) {
        ProductDocument product = products.getById(productId);
        if (!key.startsWith(keyPrefix(productId))) {
            throw new InvalidImageException("key " + key + " không thuộc sản phẩm #" + productId);
        }
        if (hasImage(product, key)) {
            return ProductResponse.from(product); // xác nhận lại lần 2: idempotent, không lỗi
        }
        StoredObject stored = storage.head(key).orElseThrow(() -> new ImageNotUploadedException(key));
        // Kiểm tra cái THẬT SỰ nằm trên S3, không phải cái client khai
        if (!EXTENSIONS.containsKey(normalize(stored.contentType())) || stored.sizeBytes() > maxSize.toBytes()) {
            throw new InvalidImageException("Object " + key + " không phải ảnh hợp lệ (" + stored.contentType() + ", "
                    + stored.sizeBytes() + " byte)");
        }
        ProductImage image = new ProductImage(
                key, storage.publicUrl(key), stored.contentType(), stored.sizeBytes(), clock.instant());
        if (!images.add(productId, image, maxPerProduct) && !hasImage(products.getById(productId), key)) {
            throw new TooManyImagesException(productId, maxPerProduct); // không thêm được mà cũng chưa có → đã đủ ảnh
        }
        cache.evict(productId);
        return ProductResponse.from(products.getById(productId));
    }

    private static String keyPrefix(Long productId) {
        return "products/" + productId + "/";
    }

    private static boolean hasImage(ProductDocument product, String key) {
        return product.images() != null
                && product.images().stream().anyMatch(image -> image.key().equals(key));
    }

    private static String normalize(String contentType) {
        return contentType == null ? "" : contentType.trim().toLowerCase(Locale.ROOT);
    }
}
