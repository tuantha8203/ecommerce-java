package io.github.tuantha8203.ecommerce.app.order.adapter.in.web;

import io.github.tuantha8203.ecommerce.app.order.application.port.in.FindOrdersUseCase;
import io.github.tuantha8203.ecommerce.app.order.application.port.in.PlaceOrderUseCase;
import io.github.tuantha8203.ecommerce.app.order.domain.Order;
import io.github.tuantha8203.ecommerce.app.shared.web.ApiProblem;
import io.github.tuantha8203.ecommerce.app.shared.web.ApiValidationProblem;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import java.net.URI;
import java.util.List;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Adapter vào: dịch HTTP ↔ use case. Chỉ biết các port vào, không biết service cụ thể hay JPA.
 */
@RestController
@RequestMapping("/api/v1/orders")
@Tag(name = "Orders", description = "Đặt hàng")
public class OrderController {

    private static final String PROBLEM_JSON = MediaType.APPLICATION_PROBLEM_JSON_VALUE;

    private final PlaceOrderUseCase placeOrder;
    private final FindOrdersUseCase findOrders;

    public OrderController(PlaceOrderUseCase placeOrder, FindOrdersUseCase findOrders) {
        this.placeOrder = placeOrder;
        this.findOrders = findOrders;
    }

    @PostMapping
    @Operation(summary = "Tạo đơn hàng", description = "Ghi đơn và mọi dòng hàng trong một transaction: một dòng lỗi thì không có gì được lưu.")
    @ApiResponse(responseCode = "201", description = "Đã tạo đơn")
    @ApiResponse(responseCode = "400", description = "Dữ liệu không hợp lệ", content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ApiValidationProblem.class)))
    @ApiResponse(responseCode = "404", description = "Có sản phẩm không tồn tại", content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ApiProblem.class)))
    public ResponseEntity<OrderResponse> create(@Valid @RequestBody CreateOrderRequest request, UriComponentsBuilder uriBuilder) {
        Order order = placeOrder.placeOrder(request.toCommand());
        URI location = uriBuilder.path("/api/v1/orders/{id}").buildAndExpand(order.id()).toUri();
        return ResponseEntity.created(location).body(OrderResponse.from(order));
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
}