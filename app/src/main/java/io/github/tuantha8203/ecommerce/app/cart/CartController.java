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
import java.util.Locale;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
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

/**
 * Giỏ thuộc về AI do server quyết định, KHÔNG do client khai (P38, OWASP A01):
 * - đã đăng nhập (JWT đã kiểm chữ ký): "u:" + sub. Header X-Cart-Id bị bỏ qua.
 * - chưa đăng nhập: "g:" + X-Cart-Id, phải là UUID v4. 122 bit ngẫu nhiên: không đoán được giỏ của người khác.
 * Mã này là "chìa khoá" của giỏ khách: ai có nó thì dùng được giỏ đó, nên client giữ như một bí mật.
 */
@Tag(name = "Cart", description = "Giỏ hàng (Redis)")
@RestController
@RequestMapping("/api/v1/cart")
public class CartController {

    static final String GUEST_CART_HEADER = "X-Cart-Id";

    /**
     * Đúng định dạng UUID phiên bản 4 (ngẫu nhiên). Từ chối "khach-1", UUID toàn số 0, UUID v1 (theo thời gian, đoán được).
     */
    private static final Pattern UUID_V4 =
            Pattern.compile("[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}");

    private static final String PROBLEM_JSON = "application/problem+json";

    private final CartService cartService;

    CartController(CartService cartService) {
        this.cartService = cartService;
    }

    @GetMapping
    @Operation(
            summary = "Xem giỏ hàng",
            description = "Đã đăng nhập: giỏ của bạn. Chưa đăng nhập: gửi X-Cart-Id (UUID v4).")
    public CartView view(
            Authentication authentication,
            @Parameter(description = "Chỉ khi CHƯA đăng nhập: UUID v4 do client tự sinh")
                    @RequestHeader(name = GUEST_CART_HEADER, required = false)
                    String guestCartId) {
        return cartService.view(ownerOf(authentication, guestCartId));
    }

    @PostMapping("/items")
    @Operation(
            summary = "Thêm sản phẩm vào giỏ",
            description = "Đã có thì cộng dồn. Tối đa 99 cái mỗi sản phẩm, 50 sản phẩm mỗi giỏ.")
    @ApiResponse(responseCode = "200", description = "Giỏ sau khi thêm")
    @ApiResponse(
            responseCode = "400",
            description = "Dữ liệu hoặc mã giỏ không hợp lệ",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ApiValidationProblem.class)))
    @ApiResponse(
            responseCode = "404",
            description = "Sản phẩm không tồn tại",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ApiProblem.class)))
    @ApiResponse(
            responseCode = "422",
            description = "Vượt giới hạn giỏ hàng",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ApiProblem.class)))
    public CartView add(
            Authentication authentication,
            @RequestHeader(name = GUEST_CART_HEADER, required = false) String guestCartId,
            @Valid @RequestBody CartItemRequest request) {
        return cartService.add(ownerOf(authentication, guestCartId), request.productId(), request.quantity());
    }

    @PutMapping("/items/{productId}")
    @Operation(summary = "Đặt số lượng của một sản phẩm", description = "Chưa có trong giỏ thì thêm mới.")
    public CartView setQuantity(
            Authentication authentication,
            @RequestHeader(name = GUEST_CART_HEADER, required = false) String guestCartId,
            @PathVariable Long productId,
            @Valid @RequestBody CartQuantityRequest request) {
        return cartService.setQuantity(ownerOf(authentication, guestCartId), productId, request.quantity());
    }

    @DeleteMapping("/items/{productId}")
    @Operation(summary = "Bỏ một sản phẩm khỏi giỏ")
    @ApiResponse(
            responseCode = "404",
            description = "Sản phẩm không có trong giỏ",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ApiProblem.class)))
    public CartView remove(
            Authentication authentication,
            @RequestHeader(name = GUEST_CART_HEADER, required = false) String guestCartId,
            @PathVariable Long productId) {
        return cartService.remove(ownerOf(authentication, guestCartId), productId);
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Xoá cả giỏ")
    public void clear(
            Authentication authentication,
            @RequestHeader(name = GUEST_CART_HEADER, required = false) String guestCartId) {
        cartService.clear(ownerOf(authentication, guestCartId));
    }

    /**
     * CHỈ token đã kiểm chữ ký mới mang danh tính người dùng. Ẩn danh (authentication null) hay đăng nhập kiểu khác → khách vãng lai.
     * sub (UUID cố định của Keycloak), không phải email: email đổi được, sub thì không.
     */
    static String ownerOf(Authentication authentication, String guestCartId) {
        if (authentication instanceof JwtAuthenticationToken jwt) {
            return "u:" + jwt.getToken().getSubject();
        }
        String id = guestCartId == null ? "" : guestCartId.trim().toLowerCase(Locale.ROOT);
        if (!UUID_V4.matcher(id).matches()) {
            throw new InvalidCartIdException();
        }
        return "g:" + id;
    }
}
