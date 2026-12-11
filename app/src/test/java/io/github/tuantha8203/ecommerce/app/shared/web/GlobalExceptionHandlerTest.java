package io.github.tuantha8203.ecommerce.app.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.ProblemDetail;
import org.springframework.mock.web.MockHttpServletRequest;

@DisplayName("GlobalExceptionHandler")
class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    @DisplayName("lỗi bất ngờ → 500 với thông điệp chung, không lộ nội dung exception")
    void unexpectedErrorHidesInternalDetails() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/products");

        ProblemDetail problem =
                handler.handleUnexpected(new IllegalStateException("password=secret123 tại db-prod-01"), request);

        assertThat(problem.getStatus()).isEqualTo(500);
        assertThat(problem.getTitle()).isEqualTo("Lỗi hệ thống");
        assertThat(problem.getInstance()).isEqualTo(URI.create("/api/v1/products"));
        assertThat(problem.getDetail())
                .isEqualTo("Đã có lỗi xảy ra. Vui lòng thử lại sau.")
                .doesNotContain("secret123")
                .doesNotContain("db-prod-01");
    }
}
