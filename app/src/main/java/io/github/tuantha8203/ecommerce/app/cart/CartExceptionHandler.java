package io.github.tuantha8203.ecommerce.app.cart;

import jakarta.servlet.http.HttpServletRequest;

import java.net.URI;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Lỗi riêng của giỏ hàng. Thiếu header, JSON sai, 404… vẫn do GlobalExceptionHandler xử lý.
 */
@RestControllerAdvice(assignableTypes = CartController.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
class CartExceptionHandler {

    @ExceptionHandler(CartLimitExceededException.class)
    ProblemDetail limitExceeded(CartLimitExceededException ex, HttpServletRequest request) {
        return problem(422, "Vượt giới hạn giỏ hàng", ex.getMessage(), request);
    }

    @ExceptionHandler(InvalidCustomerIdException.class)
    ProblemDetail invalidCustomer(InvalidCustomerIdException ex, HttpServletRequest request) {
        return problem(400, "Mã khách hàng không hợp lệ", ex.getMessage(), request);
    }

    private static ProblemDetail problem(int status, String title, String detail, HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatusCode.valueOf(status), detail);
        problem.setTitle(title);
        problem.setInstance(URI.create(request.getRequestURI()));
        return problem;
    }
}