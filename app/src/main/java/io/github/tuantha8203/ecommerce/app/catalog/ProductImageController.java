package io.github.tuantha8203.ecommerce.app.catalog;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * P35+ sẽ giới hạn cho ADMIN.
 */
@Tag(name = "Product images", description = "Upload ảnh sản phẩm thẳng lên S3 bằng presigned URL")
@RestController
@RequestMapping("/api/v1/products/{id}/images")
public class ProductImageController {

    private final ProductImageService service;

    ProductImageController(ProductImageService service) {
        this.service = service;
    }

    @PostMapping("/upload-url")
    @Operation(
            summary = "Bước 1: xin URL để upload một ảnh",
            description =
                    "App KHÔNG nhận file. Client PUT file thẳng lên uploadUrl, kèm đúng các headers, trước expiresAt.")
    public ImageUploadResponse uploadUrl(
            @Parameter(example = "1") @PathVariable Long id, @Valid @RequestBody ImageUploadRequest request) {
        return service.prepareUpload(id, request);
    }

    @PostMapping
    @Operation(
            summary = "Bước 3: xác nhận ảnh đã upload, gắn vào sản phẩm",
            description = "App kiểm tra object trên S3 (có thật, đúng loại, đúng cỡ) rồi lưu URL. Gọi lại với cùng key:"
                    + " không lỗi, không trùng.")
    public ProductResponse confirm(
            @Parameter(example = "1") @PathVariable Long id, @Valid @RequestBody ConfirmImageRequest request) {
        return service.confirm(id, request.key());
    }
}
