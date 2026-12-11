package io.github.tuantha8203.ecommerce.app.catalog;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Cache-aside cho chi tiết sản phẩm trong Redis: key catalog:product:v1:{id}, giá trị là JSON của ProductResponse.
 * Mọi lỗi Redis đều được nuốt (fail-open): cache là để nhanh hơn, không được làm hỏng chức năng.
 */
@Component
class ProductCache {

    static final String KEY_PREFIX =
            "catalog:product:v2:"; // P34: ProductResponse có thêm images → đổi version, bỏ qua cache cũ
    static final String METRIC = "catalog.product.cache.gets";

    private static final Logger log = LoggerFactory.getLogger(ProductCache.class);

    private final StringRedisTemplate redis;
    private final JsonMapper json;
    private final Duration ttl;
    private final Counter hits;
    private final Counter misses;
    private final Counter errors;

    ProductCache(
            StringRedisTemplate redis,
            JsonMapper json,
            MeterRegistry meters,
            @Value("${catalog.cache.product-ttl:10m}") Duration ttl) {
        this.redis = redis;
        this.json = json;
        this.ttl = ttl;
        this.hits = counter(meters, "hit");
        this.misses = counter(meters, "miss");
        this.errors = counter(meters, "error");
    }

    Optional<ProductResponse> get(Long id) {
        String cached;
        try {
            cached = redis.opsForValue().get(key(id));
        } catch (RuntimeException e) {
            errors.increment();
            log.warn("Không đọc được cache sản phẩm {}, đọc thẳng MongoDB: {}", id, e.getMessage());
            return Optional.empty();
        }
        if (cached == null) {
            misses.increment();
            return Optional.empty();
        }
        try {
            ProductResponse product = json.readValue(cached, ProductResponse.class);
            hits.increment();
            return Optional.of(product);
        } catch (JacksonException e) {
            // Dữ liệu trong cache không còn khớp cấu trúc ProductResponse: coi như miss và dọn đi
            misses.increment();
            log.warn("Bỏ cache hỏng của sản phẩm {}: {}", id, e.getMessage());
            evict(id);
            return Optional.empty();
        }
    }

    void put(ProductResponse product) {
        try {
            redis.opsForValue().set(key(product.id()), json.writeValueAsString(product), ttlWithJitter());
        } catch (RuntimeException e) {
            errors.increment();
            log.warn("Không ghi được cache sản phẩm {}: {}", product.id(), e.getMessage());
        }
    }

    /**
     * Gọi SAU khi đã ghi MongoDB thành công.
     */
    void evict(Long id) {
        try {
            redis.delete(key(id));
        } catch (RuntimeException e) {
            errors.increment();
            // Nghiêm trọng hơn lỗi đọc: DB đã đổi mà cache còn bản cũ, client có thể thấy dữ liệu cũ tới hết TTL
            log.error("KHÔNG xoá được cache sản phẩm {}: dữ liệu cũ có thể còn tới {}", id, ttl, e);
        }
    }

    static String key(Long id) {
        return KEY_PREFIX + id;
    }

    /**
     * TTL + 0–10% ngẫu nhiên: các key nạp cùng lúc sẽ không hết hạn cùng lúc rồi dồn tải về MongoDB.
     */
    private Duration ttlWithJitter() {
        long base = ttl.toMillis();
        return Duration.ofMillis(base + ThreadLocalRandom.current().nextLong(base / 10 + 1));
    }

    private static Counter counter(MeterRegistry meters, String result) {
        return Counter.builder(METRIC)
                .description("Số lần đọc cache chi tiết sản phẩm, theo kết quả")
                .tag("result", result)
                .register(meters);
    }
}
