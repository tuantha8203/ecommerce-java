package io.github.tuantha8203.ecommerce.app.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.github.tuantha8203.ecommerce.app.IntegrationTest;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.CategoryDocument;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.CategoryDocumentRepository;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.CategoryRef;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.MongoSequenceGenerator;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.ProductDocument;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.ProductDocumentRepository;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Đi đúng đường của client thật: app (MockMvc) ký URL → HttpClient PUT thẳng lên LocalStack → app xác nhận.
 */
@IntegrationTest
@DisplayName("Ảnh sản phẩm qua presigned URL")
class ProductImageApiTest {

    /**
     * PNG 1×1 thật (70 byte).
     */
    static final byte[] PNG = Base64.getDecoder()
            .decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNkYPhfDwAChwGA60e6kgAAAABJRU5ErkJggg==");

    /**
     * Header client HTTP tự đặt, không cho đặt tay (Content-Length tính từ body, Host từ URL).
     */
    static final Set<String> RESTRICTED = Set.of("host", "content-length", "connection", "expect", "upgrade");

    final HttpClient http = HttpClient.newHttpClient();

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ProductDocumentRepository products;

    @Autowired
    CategoryDocumentRepository categories;

    @Autowired
    MongoSequenceGenerator sequences;

    CategoryDocument category;
    Long productId;
    String sku;

    @BeforeEach
    void createProduct() {
        sku = "IMG-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        category = categories.findBySlug("ao").orElseThrow();
        productId = products.insert(new ProductDocument(
                        sequences.next("products"),
                        sku,
                        "Ao co anh",
                        null,
                        new BigDecimal("150000"),
                        CategoryRef.of(category),
                        Map.of(),
                        Instant.now()))
                .id();
    }

    @AfterEach
    void cleanUp() {
        products.deleteById(productId);
    }

    @Test
    @DisplayName("xin URL → PUT thẳng lên S3 → xác nhận: sản phẩm có ảnh, tải về đúng từng byte")
    void uploadThenConfirm() throws Exception {
        Map<String, Object> upload = requestUploadUrl("image/png", PNG.length);
        String key = (String) upload.get("key");
        assertThat(key).startsWith("products/" + productId + "/").endsWith(".png");

        assertThat(putToS3(upload, "image/png", PNG)).isEqualTo(200);

        confirm(key)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.images.length()").value(1))
                .andExpect(jsonPath("$.images[0].url").value(endsWith(key)))
                .andExpect(jsonPath("$.images[0].contentType").value("image/png"))
                .andExpect(jsonPath("$.images[0].sizeBytes").value(PNG.length));

        String url = JsonPath.read(
                mockMvc.perform(get("/api/v1/products/{id}", productId))
                        .andReturn()
                        .getResponse()
                        .getContentAsString(),
                "$.images[0].url");
        HttpResponse<byte[]> downloaded = http.send(
                HttpRequest.newBuilder(URI.create(url)).GET().build(), HttpResponse.BodyHandlers.ofByteArray());
        assertThat(downloaded.body()).isEqualTo(PNG);

        confirm(key)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.images.length()").value(1)); // xác nhận lại: không trùng
    }

    @Test
    @DisplayName("PUT với Content-Type khác cái đã ký: S3 từ chối 403")
    void s3RejectsDifferentContentType() throws Exception {
        Map<String, Object> upload = requestUploadUrl("image/png", PNG.length);

        assertThat(putToS3(upload, "image/jpeg", PNG)).isEqualTo(403);
    }

    @Test
    @DisplayName("xác nhận khi chưa upload: 422")
    void confirmBeforeUploadIsRejected() throws Exception {
        String key = (String) requestUploadUrl("image/png", PNG.length).get("key");

        confirm(key).andExpect(status().isUnprocessableContent());
    }

    @Test
    @DisplayName("xác nhận key của sản phẩm khác: 400")
    void keyOfAnotherProductIsRejected() throws Exception {
        confirm("products/999999/" + UUID.randomUUID() + ".png").andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("xin URL cho file không phải ảnh hoặc quá 5 MB: 400; sản phẩm không có: 404")
    void invalidUploadRequestsAreRejected() throws Exception {
        uploadUrl(productId, "application/pdf", 1_000).andExpect(status().isBadRequest());
        uploadUrl(productId, "image/png", 6L * 1024 * 1024).andExpect(status().isBadRequest());
        uploadUrl(999_999_999L, "image/png", 1_000).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("PUT sửa sản phẩm KHÔNG làm mất ảnh (save() ghi đè cả document)")
    void updatingProductKeepsImages() throws Exception {
        Map<String, Object> upload = requestUploadUrl("image/png", PNG.length);
        putToS3(upload, "image/png", PNG);
        confirm((String) upload.get("key")).andExpect(status().isOk());

        mockMvc.perform(put("/api/v1/products/{id}", productId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {"sku":"%s","name":"Ao co anh (sua ten)","price":160000,"categoryId":%d}\
                            """.formatted(sku, category.id())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.images.length()").value(1));
    }

    // ---------------------------------------------------------------- client

    private ResultActions uploadUrl(Long id, String contentType, long sizeBytes) throws Exception {
        return mockMvc.perform(post("/api/v1/products/{id}/images/upload-url", id)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"contentType\":\"%s\",\"sizeBytes\":%d}".formatted(contentType, sizeBytes)));
    }

    private Map<String, Object> requestUploadUrl(String contentType, long sizeBytes) throws Exception {
        String body = uploadUrl(productId, contentType, sizeBytes)
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return JsonPath.read(body, "$");
    }

    private ResultActions confirm(String key) throws Exception {
        return mockMvc.perform(post("/api/v1/products/{id}/images", productId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"key\":\"%s\"}".formatted(key)));
    }

    /**
     * Gửi đúng các header đã ký, trừ Content-Type: lấy theo tham số để thử gửi sai.
     */
    @SuppressWarnings("unchecked")
    private int putToS3(Map<String, Object> upload, String contentType, byte[] body) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create((String) upload.get("uploadUrl")))
                .PUT(HttpRequest.BodyPublishers.ofByteArray(body))
                .header("Content-Type", contentType);
        ((Map<String, String>) upload.get("headers")).forEach((name, value) -> {
            if (!RESTRICTED.contains(name.toLowerCase()) && !name.equalsIgnoreCase("content-type")) {
                request.header(name, value);
            }
        });
        return http.send(request.build(), HttpResponse.BodyHandlers.discarding())
                .statusCode();
    }
}
