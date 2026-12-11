package io.github.tuantha8203.ecommerce.app.catalog;

import io.github.tuantha8203.ecommerce.app.catalog.mongo.ProductDocument;
import io.github.tuantha8203.ecommerce.app.shared.web.ApiProblem;
import io.github.tuantha8203.ecommerce.app.shared.web.ApiValidationProblem;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@Tag(name = "Products", description = "Quản lý sản phẩm trong catalog")
@RestController
@RequestMapping("/api/v1/products")
public class ProductController {

    private static final String PROBLEM_JSON = "application/problem+json";

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping
    @Operation(
            summary = "Danh sách sản phẩm (phân trang offset)",
            description = "Có tổng số trang. Trang càng sâu càng chậm; để duyệt hết danh sách dùng /scroll.")
    @ApiResponse(responseCode = "200", description = "Một trang sản phẩm")
    @ApiResponse(
            responseCode = "400",
            description = "Tham số không hợp lệ",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ApiValidationProblem.class)))
    public ProductPage list(@Valid @ParameterObject ProductPageQuery query) {
        return productService.findPage(query);
    }

    @GetMapping("/scroll")
    @Operation(
            summary = "Danh sách sản phẩm (phân trang keyset)",
            description =
                    "Truyền nextCursor của trang trước vào ?after=. Nhanh như nhau ở mọi vị trí, không có tổng số.")
    @ApiResponse(responseCode = "200", description = "Một đoạn sản phẩm")
    @ApiResponse(
            responseCode = "400",
            description = "Tham số không hợp lệ",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ApiValidationProblem.class)))
    public ProductSlice scroll(@Valid @ParameterObject ProductScrollQuery query) {
        return productService.scroll(query);
    }

    @GetMapping("/facets")
    @Operation(
            summary = "Đếm sản phẩm theo danh mục, thương hiệu, khoảng giá và điểm đánh giá",
            description = "Một aggregation pipeline ($match + $facet) trên tập sản phẩm khớp bộ lọc.")
    @ApiResponse(responseCode = "200", description = "Kết quả đếm")
    @ApiResponse(
            responseCode = "400",
            description = "Tham số không hợp lệ",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ApiValidationProblem.class)))
    public ProductFacets facets(@Valid @ParameterObject ProductFacetsQuery query) {
        return productService.facets(query);
    }

    @GetMapping("/search")
    @Operation(
            summary = "Tìm kiếm toàn văn theo tên và mô tả",
            description = "Không phân biệt hoa thường và dấu (kể cả đ/d). Các từ được ghép bằng OR; "
                    + "đặt trong \"…\" để tìm đúng cụm từ. Khớp ở tên được tính điểm gấp 5 lần khớp ở mô tả.")
    @ApiResponse(responseCode = "200", description = "Kết quả, liên quan nhất trước")
    @ApiResponse(
            responseCode = "400",
            description = "Thiếu từ khoá hoặc tham số không hợp lệ",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ApiValidationProblem.class)))
    public ProductSearchResult search(@Valid @ParameterObject ProductSearchQuery query) {
        return productService.search(query);
    }

    @Operation(summary = "Xem một sản phẩm")
    @ApiResponse(responseCode = "200", description = "Tìm thấy")
    @ApiResponse(
            responseCode = "404",
            description = "Không có sản phẩm với id này",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ApiProblem.class)))
    @GetMapping("/{id}")
    public ProductResponse get(@Parameter(description = "Id sản phẩm", example = "1") @PathVariable Long id) {
        return productService.getDetails(id);
    }

    @Operation(summary = "Tạo sản phẩm")
    @ApiResponse(
            responseCode = "201",
            description = "Đã tạo",
            headers =
                    @Header(
                            name = "Location",
                            description = "URL của sản phẩm vừa tạo",
                            schema = @Schema(type = "string", format = "uri")))
    @ApiResponse(
            responseCode = "400",
            description = "Dữ liệu không hợp lệ hoặc JSON hỏng",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ApiValidationProblem.class)))
    @ApiResponse(
            responseCode = "404",
            description = "Không có danh mục với categoryId này (hoặc không có sản phẩm, với PUT)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ApiProblem.class)))
    @ApiResponse(
            responseCode = "409",
            description = "SKU đã tồn tại",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ApiProblem.class)))
    @PostMapping
    public ResponseEntity<ProductResponse> create(@Valid @RequestBody ProductRequest request) {
        ProductDocument created = productService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(ProductResponse.from(created));
    }

    @Operation(
            summary = "Thay thế toàn bộ một sản phẩm",
            description =
                    "PUT thay thế mọi trường. Trường bỏ trống sẽ thành rỗng. Không tự tạo mới nếu id không tồn tại.")
    @ApiResponse(responseCode = "200", description = "Đã cập nhật")
    @ApiResponse(
            responseCode = "400",
            description = "Dữ liệu không hợp lệ hoặc JSON hỏng",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ApiValidationProblem.class)))
    @ApiResponse(
            responseCode = "404",
            description = "Không có sản phẩm với id này",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ApiProblem.class)))
    @ApiResponse(
            responseCode = "404",
            description = "Không có danh mục với categoryId này (hoặc không có sản phẩm, với PUT)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ApiProblem.class)))
    @ApiResponse(
            responseCode = "409",
            description = "SKU đã tồn tại",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ApiProblem.class)))
    @PutMapping("/{id}")
    public ProductResponse update(
            @Parameter(description = "Id sản phẩm", example = "1") @PathVariable Long id,
            @Valid @RequestBody ProductRequest request) {
        return ProductResponse.from(productService.update(id, request));
    }

    @Operation(summary = "Xoá sản phẩm")
    @ApiResponse(responseCode = "204", description = "Đã xoá")
    @ApiResponse(
            responseCode = "404",
            description = "Không có sản phẩm với id này",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ApiProblem.class)))
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@Parameter(description = "Id sản phẩm", example = "1") @PathVariable Long id) {
        productService.delete(id);
    }
}
