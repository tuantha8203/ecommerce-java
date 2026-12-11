package io.github.tuantha8203.ecommerce.app.catalog.internal;

import io.github.tuantha8203.ecommerce.app.catalog.CatalogUnavailableException;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * P41: catalog-service hỏng thì monolith trả 503 + Retry-After thay vì 500.
 * 503 nói với client "lỗi tạm thời, thử lại được"; 500 nói "server có bug".
 * Áp cho mọi controller (cart, order… đều gọi ProductLookup). Phải đứng trước handler Exception.class của
 * GlobalExceptionHandler: ControllerAdvice được duyệt theo @Order, advice nào có handler khớp trước thì thắng.
 */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
class CatalogExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(CatalogExceptionHandler.class);

    static final String RETRY_AFTER_SECONDS = "5";

    @ExceptionHandler(CatalogUnavailableException.class)
    ResponseEntity<ProblemDetail> catalogUnavailable(CatalogUnavailableException ex, HttpServletRequest request) {
        // Log nguyên nhân gốc (không cần stack trace: lỗi hạ tầng, không phải bug)
        log.warn(
                "Catalog unavailable ({}) at {}: {}",
                ex.reason(),
                request.getRequestURI(),
                // toString(): tham số cuối là Throwable thì SLF4J coi là exception và in cả stack trace
                NestedExceptionUtils.getMostSpecificCause(ex).toString());

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage());
        problem.setTitle("Dịch vụ sản phẩm tạm thời không khả dụng");
        problem.setInstance(URI.create(request.getRequestURI()));
        problem.setProperty("reason", ex.reason());
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .header(HttpHeaders.RETRY_AFTER, RETRY_AFTER_SECONDS)
                .body(problem);
    }
}
