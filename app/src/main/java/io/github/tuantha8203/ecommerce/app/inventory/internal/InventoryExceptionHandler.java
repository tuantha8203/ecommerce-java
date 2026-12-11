package io.github.tuantha8203.ecommerce.app.inventory.internal;

import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Admin sửa đúng lúc có đơn đang giữ hàng: không tự thử lại, báo 409 để admin xem số mới rồi đặt lại.
 */
@RestControllerAdvice(assignableTypes = InventoryAdminController.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
class InventoryExceptionHandler {

    @ExceptionHandler(OptimisticLockingFailureException.class)
    ProblemDetail conflict(OptimisticLockingFailureException ex, HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.CONFLICT, "Tồn kho vừa bị thay đổi bởi thao tác khác. Tải lại rồi thử lại.");
        problem.setTitle("Xung đột cập nhật tồn kho");
        problem.setInstance(URI.create(request.getRequestURI()));
        return problem;
    }
}
