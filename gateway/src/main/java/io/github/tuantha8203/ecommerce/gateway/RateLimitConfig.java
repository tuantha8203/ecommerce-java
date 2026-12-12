package io.github.tuantha8203.ecommerce.gateway;

import java.net.InetSocketAddress;
import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * P43: mỗi "xô token" của rate limiter ứng với một key.
 * Có JWT → "user:{sub}": mỗi người một xô, kể cả khi nhiều người chung một IP (văn phòng, NAT của nhà mạng).
 * Không có JWT (xem sản phẩm, giỏ ẩn danh) → "ip:{địa chỉ}".
 * KHÔNG dùng resolver mặc định (PrincipalNameKeyResolver): nó trả key rỗng cho khách chưa đăng nhập,
 * và key rỗng thì gateway từ chối luôn request → API công khai bị chặn.
 * Security chạy trước filter của gateway nên principal đã có sẵn ở đây.
 */
@Configuration(proxyBeanMethods = false)
class RateLimitConfig {

    @Bean
    KeyResolver userOrIpKeyResolver() {
        return exchange -> exchange.getPrincipal()
                // Phòng hờ: nếu sau này bật anonymous(), mọi khách sẽ cùng tên "anonymousUser" và chung MỘT xô
                .filter(principal -> principal instanceof Authentication auth
                        && auth.isAuthenticated()
                        && !(auth instanceof AnonymousAuthenticationToken))
                .map(principal -> "user:" + principal.getName())
                .switchIfEmpty(Mono.fromSupplier(() -> "ip:" + clientIp(exchange)));
    }

    /**
     * IP của kết nối TCP tới gateway. Hiện client gọi thẳng :8000 nên đây là IP thật của client.
     * Khi có proxy/Ingress đứng trước (P67) thì đây sẽ là IP của proxy → phải đổi sang XForwardedRemoteAddressResolver.
     */
    private static String clientIp(ServerWebExchange exchange) {
        InetSocketAddress remote = exchange.getRequest().getRemoteAddress();
        if (remote == null || remote.getAddress() == null) {
            return "unknown";
        }
        return remote.getAddress().getHostAddress();
    }
}
