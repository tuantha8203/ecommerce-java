package io.github.tuantha8203.ecommerce.app.cart;

import io.github.tuantha8203.ecommerce.app.shared.web.ApiProblem;
import io.github.tuantha8203.ecommerce.app.shared.web.ApiValidationProblem;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Cart", description = "Giỏ hàng (Redis)")
@RestController
@RequestMapping("/api/v1/cart")
public class CartController {

    /**
     * Tạm thời: P36 sẽ lấy khách hàng từ JWT thay vì header do client tự khai.
     */
    static final String CUSTOMER_HEADER = "X-Customer-Id";

    private static final String PROBLEM_JSON = "application/problem+json";

    private final CartService cartService;

    CartController(CartService cartService) {
        this.cartService = cartService;
    }

    @GetMapping
    @Operation(summary = "Xem giỏ hàng")
    public CartView view(@Parameter(description = "Mã khách hàng", example = "khach-1") @RequestHeader(CUSTOMER_HEADER) String customerId) {
        return cartService.view(customerId);
    }

    @PostMapping("/items")
    @Operation(summary = "Thêm sản phẩm vào giỏ", description = "Đã có thì cộng dồn. Tối đa 99 cái mỗi sản phẩm, 50 sản phẩm mỗi giỏ.")
    @ApiResponse(responseCode = "200", description = "Giỏ sau khi thêm")
    @ApiResponse(responseCode = "400", description = "Dữ liệu hoặc mã khách hàng không hợp lệ", content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ApiValidationProblem.class)))
    @ApiResponse(responseCode = "404", description = "Sản phẩm không tồn tại", content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ApiProblem.class)))
    @ApiResponse(responseCode = "422", description = "Vượt giới hạn giỏ hàng", content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ApiProblem.class)))
    public CartView add(@RequestHeader(CUSTOMER_HEADER) String customerId, @Valid @RequestBody CartItemRequest request) {
        return cartService.add(customerId, request.productId(), request.quantity());
    }

    @PutMapping("/items/{productId}")
    @Operation(summary = "Đặt số lượng của một sản phẩm", description = "Chưa có trong giỏ thì thêm mới.")
    public CartView setQuantity(@RequestHeader(CUSTOMER_HEADER) String customerId, @PathVariable Long productId, @Valid @RequestBody CartQuantityRequest request) {
        return cartService.setQuantity(customerId, productId, request.quantity());
    }

    @DeleteMapping("/items/{productId}")
    @Operation(summary = "Bỏ một sản phẩm khỏi giỏ")
    @ApiResponse(responseCode = "404", description = "Sản phẩm không có trong giỏ", content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ApiProblem.class)))
    public CartView remove(@RequestHeader(CUSTOMER_HEADER) String customerId, @PathVariable Long productId) {
        return cartService.remove(customerId, productId);
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Xoá cả giỏ")
    public void clear(@RequestHeader(CUSTOMER_HEADER) String customerId) {
        cartService.clear(customerId);
    }
}