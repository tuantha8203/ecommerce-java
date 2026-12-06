package io.github.tuantha8203.ecommerce.app.catalog;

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
import java.util.List;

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

    @Operation(summary = "Liệt kê sản phẩm", description = "Trả về toàn bộ sản phẩm, sắp theo id. Chưa phân trang (P15).")
    @ApiResponse(responseCode = "200", description = "Danh sách sản phẩm")
    @GetMapping
    public List<ProductResponse> list() {
        return productService.findAll().stream().map(ProductResponse::from).toList();
    }

    @Operation(summary = "Xem một sản phẩm")
    @ApiResponse(responseCode = "200", description = "Tìm thấy")
    @ApiResponse(responseCode = "404", description = "Không có sản phẩm với id này", content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ApiProblem.class)))
    @GetMapping("/{id}")
    public ProductResponse get(@Parameter(description = "Id sản phẩm", example = "1") @PathVariable Long id) {
        return ProductResponse.from(productService.getById(id));
    }

    @Operation(summary = "Tạo sản phẩm")
    @ApiResponse(responseCode = "201", description = "Đã tạo", headers = @Header(name = "Location", description = "URL của sản phẩm vừa tạo", schema = @Schema(type = "string", format = "uri")))
    @ApiResponse(responseCode = "400", description = "Dữ liệu không hợp lệ hoặc JSON hỏng", content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ApiValidationProblem.class)))
    @ApiResponse(responseCode = "404", description = "Không có danh mục với categoryId này (hoặc không có sản phẩm, với PUT)", content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ApiProblem.class)))
    @ApiResponse(responseCode = "409", description = "SKU đã tồn tại", content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ApiProblem.class)))
    @PostMapping
    public ResponseEntity<ProductResponse> create(@Valid @RequestBody ProductRequest request) {
        Product created = productService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(created.getId()).toUri();
        return ResponseEntity.created(location).body(ProductResponse.from(created));
    }

    @Operation(summary = "Thay thế toàn bộ một sản phẩm", description = "PUT thay thế mọi trường. Trường bỏ trống sẽ thành rỗng. Không tự tạo mới nếu id không tồn tại.")
    @ApiResponse(responseCode = "200", description = "Đã cập nhật")
    @ApiResponse(responseCode = "400", description = "Dữ liệu không hợp lệ hoặc JSON hỏng", content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ApiValidationProblem.class)))
    @ApiResponse(responseCode = "404", description = "Không có sản phẩm với id này", content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ApiProblem.class)))
    @ApiResponse(responseCode = "404", description = "Không có danh mục với categoryId này (hoặc không có sản phẩm, với PUT)", content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ApiProblem.class)))
    @ApiResponse(responseCode = "409", description = "SKU đã tồn tại", content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ApiProblem.class)))
    @PutMapping("/{id}")
    public ProductResponse update(@Parameter(description = "Id sản phẩm", example = "1") @PathVariable Long id, @Valid @RequestBody ProductRequest request) {
        return ProductResponse.from(productService.update(id, request));
    }

    @Operation(summary = "Xoá sản phẩm")
    @ApiResponse(responseCode = "204", description = "Đã xoá")
    @ApiResponse(responseCode = "404", description = "Không có sản phẩm với id này", content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ApiProblem.class)))
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@Parameter(description = "Id sản phẩm", example = "1") @PathVariable Long id) {
        productService.delete(id);
    }
}