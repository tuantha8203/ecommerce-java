package io.github.tuantha8203.ecommerce.app.order.adapter.in.web;

import io.github.tuantha8203.ecommerce.app.order.application.port.in.ChangeOrderStatusUseCase;
import io.github.tuantha8203.ecommerce.app.order.application.port.in.FindOrdersUseCase;
import io.github.tuantha8203.ecommerce.app.order.application.port.in.PlaceOrderResult;
import io.github.tuantha8203.ecommerce.app.order.application.port.in.PlaceOrderUseCase;
import io.github.tuantha8203.ecommerce.app.shared.web.ApiProblem;
import io.github.tuantha8203.ecommerce.app.shared.web.ApiValidationProblem;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import io.github.tuantha8203.ecommerce.app.order.application.port.in.PayOrderCommand;
import io.github.tuantha8203.ecommerce.app.order.application.port.in.PayOrderUseCase;

import java.net.URI;
import java.util.List;
import java.util.regex.Pattern;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Adapter vào: dịch HTTP ↔ use case. Chỉ biết các port vào, không biết service cụ thể hay JPA.
 */
@RestController
@RequestMapping("/api/v1/orders")
@Tag(name = "Orders", description = "Đặt hàng và vòng đời đơn hàng")
public class OrderController {

    static final String IDEMPOTENCY_KEY = "Idempotency-Key";
    static final String IDEMPOTENT_REPLAYED = "Idempotent-Replayed";

    private static final String PROBLEM_JSON = MediaType.APPLICATION_PROBLEM_JSON_VALUE;
    private static final Pattern KEY_FORMAT = Pattern.compile("[A-Za-z0-9_-]{1,64}");

    private final PlaceOrderUseCase placeOrder;
    private final FindOrdersUseCase findOrders;
    private final ChangeOrderStatusUseCase changeStatus;
    private final PayOrderUseCase payOrder;

    public OrderController(PlaceOrderUseCase placeOrder, FindOrdersUseCase findOrders, ChangeOrderStatusUseCase changeStatus, PayOrderUseCase payOrder) {
        this.placeOrder = placeOrder;
        this.findOrders = findOrders;
        this.changeStatus = changeStatus;
        this.payOrder = payOrder;
    }

    @PostMapping
    @Operation(summary = "Tạo đơn hàng", description = "Ghi đơn, dòng hàng và giữ hàng trong một transaction. Gửi kèm Idempotency-Key (ví dụ một UUID " + "cho mỗi lần bấm 'Đặt hàng') để gửi lại an toàn: cùng khoá thì trả lại đúng đơn đã tạo.")
    @ApiResponse(responseCode = "201", description = "Đã tạo đơn (hoặc trả lại đơn đã tạo nếu có header Idempotent-Replayed)")
    @ApiResponse(responseCode = "400", description = "Dữ liệu hoặc Idempotency-Key không hợp lệ", content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ApiValidationProblem.class)))
    @ApiResponse(responseCode = "404", description = "Có sản phẩm không tồn tại", content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ApiProblem.class)))
    @ApiResponse(responseCode = "409", description = "Không đủ hàng, hoặc xung đột khi giữ hàng", content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ApiProblem.class)))
    @ApiResponse(responseCode = "422", description = "Vi phạm quy tắc nghiệp vụ, hoặc Idempotency-Key đã dùng cho request khác", content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ApiProblem.class)))
    public ResponseEntity<OrderResponse> create(@Parameter(description = "Khoá duy nhất cho một ý định đặt hàng, 1–64 ký tự [A-Za-z0-9_-]", example = "3f1c2b9e-6a4d-4e8a-9c1b-2d5e7f8a9b0c") @RequestHeader(name = IDEMPOTENCY_KEY, required = false) String idempotencyKey, @Valid @RequestBody CreateOrderRequest request, UriComponentsBuilder uriBuilder) {
        if (idempotencyKey != null && !KEY_FORMAT.matcher(idempotencyKey).matches()) {
            throw new InvalidIdempotencyKeyException();
        }
        PlaceOrderResult result = placeOrder.place(request.toCommand(idempotencyKey));
        URI location = uriBuilder.path("/api/v1/orders/{id}").buildAndExpand(result.order().id()).toUri();
        ResponseEntity.BodyBuilder response = ResponseEntity.created(location);
        if (result.replayed()) {
            response.header(IDEMPOTENT_REPLAYED, "true");
        }
        return response.body(OrderResponse.from(result.order()));
    }

    @GetMapping
    @Operation(summary = "Các đơn gần nhất của một khách hàng", description = "Mới nhất trước, kèm dòng hàng.")
    @ApiResponse(responseCode = "200", description = "Danh sách đơn")
    @ApiResponse(responseCode = "400", description = "Tham số không hợp lệ", content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ApiValidationProblem.class)))
    public List<OrderResponse> list(@Valid @ParameterObject OrderListQuery query) {
        return findOrders.findRecent(query.customerEmail(), query.sizeOrDefault()).stream().map(OrderResponse::from).toList();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Xem một đơn hàng")
    @ApiResponse(responseCode = "200", description = "Tìm thấy")
    @ApiResponse(responseCode = "404", description = "Không có đơn với id này", content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ApiProblem.class)))
    public OrderResponse getById(@PathVariable Long id) {
        return OrderResponse.from(findOrders.getById(id));
    }

    // ---- vòng đời (P29). P35–P37: khách chỉ được huỷ đơn của mình; các bước khác dành cho admin/hệ thống.

    @PostMapping("/{id}/pay")
    @Operation(summary = "Admin xác nhận đã thanh toán thủ công (PENDING → PAID)", description = "Tạm thời; P30 (thanh toán) sẽ gọi bước này.")
    @ApiResponse(responseCode = "409", description = "Không thể chuyển trạng thái, hoặc đơn vừa bị thay đổi", content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ApiProblem.class)))
    public OrderResponse pay(@PathVariable Long id) {
        return OrderResponse.from(changeStatus.pay(id));
    }

    @PostMapping("/{id}/payments")
    @Operation(summary = "Thanh toán đơn hàng", description = "Chọn phương thức (GET /api/v1/payment-methods). Thành công → PAID. " + "Bị từ chối → 402, đơn giữ PENDING, lần thử vẫn được ghi lại.")
    @ApiResponse(responseCode = "200", description = "Đã thanh toán (hoặc COD được chấp nhận)")
    @ApiResponse(responseCode = "402", description = "Bị từ chối", content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ApiProblem.class)))
    @ApiResponse(responseCode = "409", description = "Đơn không ở trạng thái chờ thanh toán", content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ApiProblem.class)))
    @ApiResponse(responseCode = "422", description = "Phương thức thanh toán không hỗ trợ", content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ApiProblem.class)))
    public OrderPaymentResponse payOrder(@PathVariable Long id, @Valid @RequestBody PayOrderRequest request) {
        return OrderPaymentResponse.from(payOrder.payOrder(new PayOrderCommand(id, request.method(), request.token())));
    }

    @PostMapping("/{id}/ship")
    @Operation(summary = "Giao cho đơn vị vận chuyển (PAID → SHIPPED)", description = "Hàng đang giữ rời kho.")
    public OrderResponse ship(@PathVariable Long id) {
        return OrderResponse.from(changeStatus.ship(id));
    }

    @PostMapping("/{id}/deliver")
    @Operation(summary = "Đã giao tới khách (SHIPPED → DELIVERED)")
    public OrderResponse deliver(@PathVariable Long id) {
        return OrderResponse.from(changeStatus.deliver(id));
    }

    @PostMapping("/{id}/cancel")
    @Operation(summary = "Huỷ đơn (PENDING/PAID → CANCELLED)", description = "Nhả hàng đã giữ. Đơn đã giao đi thì không huỷ được.")
    public OrderResponse cancel(@PathVariable Long id) {
        return OrderResponse.from(changeStatus.cancel(id));
    }
}