package io.github.tuantha8203.ecommerce.app.order.application.port.in;

/**
 * AI đang gọi use case. Web adapter dựng từ access token; application không biết JWT hay Spring Security là gì.
 * email: claim "email" của token; null nếu không có (tài khoản kỹ thuật, user giả trong test).
 */
public record Requester(String name, String email, boolean admin) {

    /**
     * Email không phân biệt hoa thường. Không có email thì không sở hữu gì.
     */
    public boolean owns(String customerEmail) {
        return email != null && customerEmail != null && email.equalsIgnoreCase(customerEmail);
    }
}
