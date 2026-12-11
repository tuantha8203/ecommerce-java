package io.github.tuantha8203.ecommerce.app.catalog;

import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Giống InventoryExceptionHandler: chỉ áp cho controller ảnh. 404 (sản phẩm không có) và lỗi validation vẫn do handler chung lo.
 */
@RestControllerAdvice(assignableTypes = ProductImageController.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
class ProductImageExceptionHandler {

    @ExceptionHandler(InvalidImageException.class)
    ProblemDetail invalid(InvalidImageException ex, HttpServletRequest request) {
        return problem(HttpStatus.BAD_REQUEST, "Ảnh không hợp lệ", ex, request);
    }

    @ExceptionHandler(ImageNotUploadedException.class)
    ProblemDetail notUploaded(ImageNotUploadedException ex, HttpServletRequest request) {
        return problem(HttpStatus.UNPROCESSABLE_CONTENT, "Ảnh chưa được upload", ex, request);
    }

    @ExceptionHandler(TooManyImagesException.class)
    ProblemDetail tooMany(TooManyImagesException ex, HttpServletRequest request) {
        return problem(HttpStatus.CONFLICT, "Quá số ảnh cho phép", ex, request);
    }

    private static ProblemDetail problem(
            HttpStatus status, String title, RuntimeException ex, HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, ex.getMessage());
        problem.setTitle(title);
        problem.setInstance(URI.create(request.getRequestURI()));
        return problem;
    }
}
