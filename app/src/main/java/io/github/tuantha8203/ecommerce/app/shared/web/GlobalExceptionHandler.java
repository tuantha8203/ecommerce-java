package io.github.tuantha8203.ecommerce.app.shared.web;

import io.github.tuantha8203.ecommerce.app.shared.error.ResourceNotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.util.Comparator;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Một chỗ duy nhất biến exception thành response lỗi theo chuẩn Problem Details (RFC 9457).
 * Lớp cha ResponseEntityExceptionHandler đã xử lý sẵn các lỗi của Spring MVC
 * (404 URL không tồn tại, 405 sai method, 415 sai Content-Type…) theo cùng định dạng.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /**
     * 400: dữ liệu không qua được @Valid.
     */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<FieldViolation> errors = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> new FieldViolation(error.getField(), error.getDefaultMessage()))
                .sorted(Comparator.comparing(FieldViolation::field))
                .toList();

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, "Dữ liệu gửi lên không hợp lệ.");
        problem.setTitle("Dữ liệu không hợp lệ");
        problem.setProperty("errors", errors);
        return handleExceptionInternal(ex, problem, headers, status, request);
    }

    /**
     * 400: body không phải JSON hợp lệ, hoặc sai kiểu dữ liệu (ví dụ price là chữ).
     */
    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(
            HttpMessageNotReadableException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                status, "Body của request không phải JSON hợp lệ hoặc có trường sai kiểu dữ liệu.");
        problem.setTitle("Không đọc được request");
        return handleExceptionInternal(ex, problem, headers, status, request);
    }

    /**
     * 404: tài nguyên nghiệp vụ không tồn tại.
     */
    @ExceptionHandler(ResourceNotFoundException.class)
    ProblemDetail handleNotFound(ResourceNotFoundException ex, HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        problem.setTitle("Không tìm thấy");
        problem.setInstance(URI.create(request.getRequestURI()));
        return problem;
    }

    /**
     * 409: vi phạm ràng buộc của database (ví dụ SKU đã tồn tại). Không lộ tên constraint ra ngoài.
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail handleConflict(DataIntegrityViolationException ex, HttpServletRequest request) {
        log.warn(
                "Data integrity violation at {}: {}",
                request.getRequestURI(),
                ex.getMostSpecificCause().getMessage());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.CONFLICT, "Dữ liệu xung đột với dữ liệu đã có (ví dụ SKU đã tồn tại).");
        problem.setTitle("Xung đột dữ liệu");
        problem.setInstance(URI.create(request.getRequestURI()));
        return problem;
    }

    /**
     * P37: @PreAuthorize ném AccessDeniedException BÊN TRONG controller (lỗi ở filter thì không tới đây).
     * Không có handler này, handler Exception.class bên dưới sẽ biến "không có quyền" thành 500.
     * Ném lại: exception ra khỏi DispatcherServlet, ExceptionTranslationFilter trả 401/403 như mọi lỗi phân quyền khác.
     */
    @ExceptionHandler({AccessDeniedException.class, AuthenticationException.class})
    void rethrowSecurityException(RuntimeException ex) {
        throw ex;
    }

    /**
     * 500: mọi lỗi không lường trước. Log đầy đủ ở server, client chỉ nhận thông điệp chung.
     */
    @ExceptionHandler(Exception.class)
    ProblemDetail handleUnexpected(Exception ex, HttpServletRequest request) {
        log.error("Unexpected error at {}", request.getRequestURI(), ex);
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.INTERNAL_SERVER_ERROR, "Đã có lỗi xảy ra. Vui lòng thử lại sau.");
        problem.setTitle("Lỗi hệ thống");
        problem.setInstance(URI.create(request.getRequestURI()));
        return problem;
    }

    /**
     * Mọi response lỗi do lớp cha tạo (400, 405, 415…) đều đi qua đây trước khi trả về.
     * Gắn instance = đường dẫn request nếu chưa có, để mọi lỗi cùng một khung.
     */
    @Override
    protected ResponseEntity<Object> createResponseEntity(
            Object body, HttpHeaders headers, HttpStatusCode statusCode, WebRequest request) {
        if (body instanceof ProblemDetail problem
                && problem.getInstance() == null
                && request instanceof ServletWebRequest servletRequest) {
            problem.setInstance(URI.create(servletRequest.getRequest().getRequestURI()));
        }
        return super.createResponseEntity(body, headers, statusCode, request);
    }
}
