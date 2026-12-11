package io.github.tuantha8203.ecommerce.common.security;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.server.resource.web.BearerTokenAuthenticationEntryPoint;
import org.springframework.security.web.AuthenticationEntryPoint;
import tools.jackson.databind.json.JsonMapper;

/**
 * 401/403 xảy ra TRONG filter, trước khi tới DispatcherServlet: GlobalExceptionHandler không bao giờ thấy chúng.
 * Vì vậy phải tự viết response, theo cùng khung Problem Details (RFC 9457) như mọi lỗi khác.
 * P40: bean do ProblemResponsesAutoConfiguration tạo; mỗi service gắn vào SecurityFilterChain của mình.
 */
public class ProblemResponses {

    /**
     * Đặt status và header WWW-Authenticate đúng RFC 6750: "Bearer" hoặc "Bearer error="invalid_token", error_description="…"".
     */
    private final AuthenticationEntryPoint bearer = new BearerTokenAuthenticationEntryPoint();

    private final JsonMapper json;

    public ProblemResponses(JsonMapper json) {
        this.json = json;
    }

    /**
     * AuthenticationEntryPoint: không có token, hoặc token bị từ chối (sai chữ ký, sai iss/aud, hết hạn…).
     */
    public void unauthorized(HttpServletRequest request, HttpServletResponse response, AuthenticationException ex)
            throws IOException, ServletException {
        bearer.commence(request, response, ex);
        if (ex instanceof OAuth2AuthenticationException) {
            write(
                    request,
                    response,
                    HttpStatus.valueOf(response.getStatus()),
                    "Token không hợp lệ",
                    "Access token không hợp lệ hoặc đã hết hạn: lấy token mới từ Keycloak.");
        } else {
            write(
                    request,
                    response,
                    HttpStatus.UNAUTHORIZED,
                    "Chưa đăng nhập",
                    "Cần access token (Authorization: Bearer …) để dùng API này.");
        }
    }

    /**
     * AccessDeniedHandler: token hợp lệ, nhưng không có role cần thiết.
     */
    public void forbidden(HttpServletRequest request, HttpServletResponse response, AccessDeniedException ex)
            throws IOException {
        write(request, response, HttpStatus.FORBIDDEN, "Không có quyền", "Tài khoản này không được phép dùng API này.");
    }

    private void write(
            HttpServletRequest request, HttpServletResponse response, HttpStatus status, String title, String detail)
            throws IOException {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("type", "about:blank");
        body.put("title", title);
        body.put("status", status.value());
        body.put("detail", detail);
        body.put("instance", request.getRequestURI());
        response.setStatus(status.value());
        // Không đặt charset: JSON luôn là UTF-8 (RFC 8259), và ta ghi bytes qua OutputStream. Khớp với lỗi từ
        // GlobalExceptionHandler.
        response.setContentType("application/problem+json");
        json.writeValue(response.getOutputStream(), body);
    }
}
