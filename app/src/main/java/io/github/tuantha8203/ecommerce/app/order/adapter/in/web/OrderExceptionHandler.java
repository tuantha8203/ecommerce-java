package io.github.tuantha8203.ecommerce.app.order.adapter.in.web;

import io.github.tuantha8203.ecommerce.app.order.domain.OrderRuleViolationException;
import jakarta.servlet.http.HttpServletRequest;

import java.net.URI;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Dịch lỗi nghiệp vụ của domain thành 422 Problem Details.
 * HIGHEST_PRECEDENCE: Spring chọn advice ĐẦU TIÊN (theo thứ tự) có handler khớp, không phải handler cụ thể nhất
 * giữa các advice. Nếu handler chung có @ExceptionHandler(Exception.class) đứng trước, nó sẽ "nuốt" lỗi này thành 500.
 */
@RestControllerAdvice(assignableTypes = OrderController.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
class OrderExceptionHandler {

    /**
     * 422: Spring 7 đổi tên hằng số (UNPROCESSABLE_ENTITY → UNPROCESSABLE_CONTENT), dùng số cho chắc.
     */
    private static final HttpStatusCode UNPROCESSABLE = HttpStatusCode.valueOf(422);

    @ExceptionHandler(OrderRuleViolationException.class)
    ProblemDetail handleRuleViolation(OrderRuleViolationException ex, HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(UNPROCESSABLE, ex.getMessage());
        problem.setTitle("Vi phạm quy tắc nghiệp vụ");
        // Spring KHÔNG tự điền instance khi handler trả ProblemDetail: tự điền để khớp các lỗi 400/404 khác
        problem.setInstance(URI.create(request.getRequestURI()));
        return problem;
    }
}