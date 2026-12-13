package io.github.tuantha8203.ecommerce.app.order.adapter.in.web;

import io.github.tuantha8203.ecommerce.app.order.application.CheckoutInProgressException;
import io.github.tuantha8203.ecommerce.app.order.application.CustomerEmailRequiredException;
import io.github.tuantha8203.ecommerce.app.order.application.IdempotencyKeyReusedException;
import io.github.tuantha8203.ecommerce.app.order.application.InvalidPaymentMethodException;
import io.github.tuantha8203.ecommerce.app.order.application.OrderAccessDeniedException;
import io.github.tuantha8203.ecommerce.app.order.application.OrderConflictException;
import io.github.tuantha8203.ecommerce.app.order.application.OutOfStockException;
import io.github.tuantha8203.ecommerce.app.order.application.PaymentDeclinedException;
import io.github.tuantha8203.ecommerce.app.order.application.PaymentUnavailableException;
import io.github.tuantha8203.ecommerce.app.order.application.UnknownPromotionException;
import io.github.tuantha8203.ecommerce.app.order.domain.IllegalOrderStatusTransitionException;
import io.github.tuantha8203.ecommerce.app.order.domain.OrderRuleViolationException;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Dịch lỗi nghiệp vụ của order thành Problem Details.
 * HIGHEST_PRECEDENCE: Spring chọn advice ĐẦU TIÊN có handler khớp; không có nó, handler Exception.class chung sẽ trả 500.
 */
@RestControllerAdvice(assignableTypes = {OrderController.class, OrderHistoryController.class})
@Order(Ordered.HIGHEST_PRECEDENCE)
class OrderExceptionHandler {

    @ExceptionHandler(OrderRuleViolationException.class)
    ProblemDetail handleRuleViolation(OrderRuleViolationException ex, HttpServletRequest request) {
        return problem(422, "Vi phạm quy tắc nghiệp vụ", ex.getMessage(), request);
    }

    /**
     * 409: yêu cầu hợp lệ nhưng xung đột với trạng thái hiện tại (hết hàng). Không thử lại: thử lại vẫn hết.
     */
    @ExceptionHandler(OutOfStockException.class)
    ProblemDetail handleOutOfStock(OutOfStockException ex, HttpServletRequest request) {
        return problem(409, "Không đủ hàng", ex.getMessage(), request);
    }

    @ExceptionHandler(OrderConflictException.class)
    ProblemDetail handleConflict(OrderConflictException ex, HttpServletRequest request) {
        return problem(409, "Xung đột khi giữ hàng", ex.getMessage(), request);
    }

    /** P47: saga còn chờ kho → 409. Client thử lại sau vài giây. */
    @ExceptionHandler(CheckoutInProgressException.class)
    ProblemDetail handleCheckoutInProgress(CheckoutInProgressException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        problem.setTitle("Checkout in progress");
        problem.setProperty("orderId", ex.orderId());
        return problem;
    }

    /**
     * 422 (theo bản nháp IETF về Idempotency-Key): cùng khoá nhưng nội dung khác.
     */
    @ExceptionHandler(IdempotencyKeyReusedException.class)
    ProblemDetail handleKeyReused(IdempotencyKeyReusedException ex, HttpServletRequest request) {
        return problem(422, "Idempotency-Key đã dùng cho request khác", ex.getMessage(), request);
    }

    @ExceptionHandler(InvalidIdempotencyKeyException.class)
    ProblemDetail handleInvalidKey(InvalidIdempotencyKeyException ex, HttpServletRequest request) {
        return problem(400, "Idempotency-Key không hợp lệ", ex.getMessage(), request);
    }

    /**
     * 409: bước chuyển không có trong bảng trạng thái (P29).
     */
    @ExceptionHandler(IllegalOrderStatusTransitionException.class)
    ProblemDetail handleIllegalTransition(IllegalOrderStatusTransitionException ex, HttpServletRequest request) {
        return problem(409, "Không thể chuyển trạng thái đơn hàng", ex.getMessage(), request);
    }

    /**
     * 409: thao tác khác vừa đổi đơn này (version) hoặc đang giữ khoá kho. Client tải lại rồi quyết định tiếp.
     */
    @ExceptionHandler(ConcurrencyFailureException.class)
    ProblemDetail handleConcurrentChange(ConcurrencyFailureException ex, HttpServletRequest request) {
        return problem(
                409,
                "Đơn hàng vừa bị thay đổi",
                "Đơn hàng vừa được thay đổi bởi thao tác khác. Tải lại rồi thử lại.",
                request);
    }

    private static ProblemDetail problem(int status, String title, String detail, HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatusCode.valueOf(status), detail);
        problem.setTitle(title);
        // Spring KHÔNG tự điền instance khi handler trả ProblemDetail: tự điền để khớp các lỗi khác
        problem.setInstance(URI.create(request.getRequestURI()));
        return problem;
    }

    @ExceptionHandler(UnknownPromotionException.class)
    ProblemDetail handleUnknownPromotion(UnknownPromotionException ex, HttpServletRequest request) {
        return problem(422, "Mã khuyến mãi không hợp lệ", ex.getMessage(), request);
    }

    @ExceptionHandler(InvalidPaymentMethodException.class)
    ProblemDetail handleInvalidPaymentMethod(InvalidPaymentMethodException ex, HttpServletRequest request) {
        return problem(422, "Phương thức thanh toán không hợp lệ", ex.getMessage(), request);
    }

    /** P48: cổng thanh toán có sự cố (sập, chậm quá timeout, circuit đang mở) → 503 + Retry-After. */
    @ExceptionHandler(PaymentUnavailableException.class)
    ResponseEntity<ProblemDetail> handlePaymentUnavailable(PaymentUnavailableException ex, HttpServletRequest request) {
        ProblemDetail body = problem(503, "Cổng thanh toán tạm thời không khả dụng", ex.getMessage(), request);
        return ResponseEntity.status(503)
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(ex.retryAfter().toSeconds()))
                .body(body);
    }

    /**
     * 402 Payment Required: bị từ chối; kèm paymentId để khách/hỗ trợ tra lại lần thử.
     */
    @ExceptionHandler(PaymentDeclinedException.class)
    ProblemDetail handlePaymentDeclined(PaymentDeclinedException ex, HttpServletRequest request) {
        ProblemDetail problem = problem(402, "Thanh toán bị từ chối", ex.getMessage(), request);
        problem.setProperty("paymentId", ex.paymentId());
        return problem;
    }

    /**
     * 403 (P37): đã đăng nhập, nhưng đơn/khách này không phải của bạn. Cùng title với 403 của Spring Security.
     */
    @ExceptionHandler(OrderAccessDeniedException.class)
    ProblemDetail handleAccessDenied(OrderAccessDeniedException ex, HttpServletRequest request) {
        return problem(403, "Không có quyền", ex.getMessage(), request);
    }

    @ExceptionHandler(CustomerEmailRequiredException.class)
    ProblemDetail handleCustomerRequired(CustomerEmailRequiredException ex, HttpServletRequest request) {
        return problem(400, "Thiếu khách hàng", ex.getMessage(), request);
    }
}
