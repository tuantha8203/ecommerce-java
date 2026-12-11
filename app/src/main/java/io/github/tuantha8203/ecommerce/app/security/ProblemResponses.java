package io.github.tuantha8203.ecommerce.app.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * 401/403 xảy ra TRONG filter, trước khi tới DispatcherServlet: GlobalExceptionHandler không bao giờ thấy chúng.
 * Vì vậy phải tự viết response, theo cùng khung Problem Details (RFC 9457) như mọi lỗi khác.
 * KHÔNG đưa ex.getMessage() ra ngoài: "sai mật khẩu" và "không có user" phải trông giống hệt nhau (chống dò tài khoản).
 */
@Component
class ProblemResponses {

    private final JsonMapper json;

    ProblemResponses(JsonMapper json) {
        this.json = json;
    }

    /**
     * AuthenticationEntryPoint: chưa đăng nhập, hoặc đăng nhập thất bại.
     */
    void unauthorized(HttpServletRequest request, HttpServletResponse response, AuthenticationException ex) throws IOException {
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Basic realm=\"ecommerce\""); // RFC 9110: 401 phải nói cách đăng nhập
        write(request, response, HttpStatus.UNAUTHORIZED, "Chưa đăng nhập", "Cần đăng nhập để dùng API này.");
    }

    /**
     * AccessDeniedHandler: đã biết bạn là ai, nhưng bạn không được làm việc này.
     */
    void forbidden(HttpServletRequest request, HttpServletResponse response, AccessDeniedException ex) throws IOException {
        write(request, response, HttpStatus.FORBIDDEN, "Không có quyền", "Tài khoản này không được phép dùng API này.");
    }

    private void write(HttpServletRequest request, HttpServletResponse response, HttpStatus status, String title, String detail) throws IOException {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("type", "about:blank");
        body.put("title", title);
        body.put("status", status.value());
        body.put("detail", detail);
        body.put("instance", request.getRequestURI());
        response.setStatus(status.value());
        // Không đặt charset: JSON luôn là UTF-8 (RFC 8259), và ta ghi bytes qua OutputStream. Khớp với lỗi từ GlobalExceptionHandler.
        response.setContentType("application/problem+json");
        json.writeValue(response.getOutputStream(), body);
    }
}