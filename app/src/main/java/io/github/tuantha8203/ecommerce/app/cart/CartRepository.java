package io.github.tuantha8203.ecommerce.app.cart;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Repository;

/**
 * Giỏ hàng = một Redis HASH: key cart:{customerId}, field = productId, value = số lượng.
 * Mọi thao tác "đọc → kiểm tra → ghi → gia hạn" chạy trong Lua: Redis thực thi cả script như MỘT lệnh,
 * không request nào chen vào giữa, và không thể có giỏ được ghi mà thiếu TTL.
 */
@Repository
class CartRepository {

    static final int MAX_QUANTITY_PER_ITEM = 99;
    static final int MAX_LINES = 50;

    /**
     * Kết quả của script khi vượt giới hạn.
     */
    static final long OVER_ITEM_LIMIT = -1;

    static final long OVER_LINE_LIMIT = -2;

    private static final String KEY_PREFIX = "cart:";

    /**
     * KEYS[1]=giỏ; ARGV: productId, số cần cộng, tối đa mỗi sản phẩm, tối đa số dòng, TTL (giây).
     */
    private static final RedisScript<Long> ADD = RedisScript.of("""
            local current = tonumber(redis.call('HGET', KEYS[1], ARGV[1]) or '0')
            if current == 0 and redis.call('HLEN', KEYS[1]) >= tonumber(ARGV[4]) then
              return -2
            end
            local updated = current + tonumber(ARGV[2])
            if updated > tonumber(ARGV[3]) then
              return -1
            end
            redis.call('HSET', KEYS[1], ARGV[1], updated)
            redis.call('EXPIRE', KEYS[1], ARGV[5])
            return updated
            """, Long.class);

    /**
     * KEYS[1]=giỏ; ARGV: productId, số lượng mới, tối đa số dòng, TTL (giây).
     */
    private static final RedisScript<Long> SET = RedisScript.of("""
            if redis.call('HEXISTS', KEYS[1], ARGV[1]) == 0 and redis.call('HLEN', KEYS[1]) >= tonumber(ARGV[3]) then
              return -2
            end
            redis.call('HSET', KEYS[1], ARGV[1], ARGV[2])
            redis.call('EXPIRE', KEYS[1], ARGV[4])
            return tonumber(ARGV[2])
            """, Long.class);

    private final StringRedisTemplate redis;
    private final HashOperations<String, String, String> hash;
    private final Duration ttl;

    CartRepository(StringRedisTemplate redis, @Value("${cart.ttl:30d}") Duration ttl) {
        this.redis = redis;
        this.hash = redis.opsForHash();
        this.ttl = ttl;
    }

    /**
     * productId → số lượng, sắp theo productId. Giỏ không tồn tại (hoặc đã hết hạn) → map rỗng.
     */
    Map<Long, Integer> findAll(String customerId) {
        Map<Long, Integer> items = new TreeMap<>();
        hash.entries(key(customerId))
                .forEach((productId, quantity) -> items.put(Long.valueOf(productId), Integer.valueOf(quantity)));
        return items;
    }

    /**
     * @return số lượng mới, hoặc OVER_ITEM_LIMIT / OVER_LINE_LIMIT
     */
    long add(String customerId, Long productId, int quantity) {
        return redis.execute(
                ADD,
                List.of(key(customerId)),
                productId.toString(),
                String.valueOf(quantity),
                String.valueOf(MAX_QUANTITY_PER_ITEM),
                String.valueOf(MAX_LINES),
                String.valueOf(ttl.toSeconds()));
    }

    /**
     * @return số lượng mới, hoặc OVER_LINE_LIMIT
     */
    long set(String customerId, Long productId, int quantity) {
        return redis.execute(
                SET,
                List.of(key(customerId)),
                productId.toString(),
                String.valueOf(quantity),
                String.valueOf(MAX_LINES),
                String.valueOf(ttl.toSeconds()));
    }

    /**
     * HDEL rồi gia hạn: KHÔNG cần nguyên tử. HDEL không bao giờ tạo key mới, nên dù app chết giữa 2 lệnh
     * cũng không thể sinh ra giỏ thiếu TTL. Hash rỗng sau HDEL thì Redis tự xoá key, EXPIRE không làm gì.
     */
    boolean remove(String customerId, Long productId) {
        String key = key(customerId);
        boolean removed = hash.delete(key, productId.toString()) > 0;
        if (removed) {
            redis.expire(key, ttl);
        }
        return removed;
    }

    void clear(String customerId) {
        redis.delete(key(customerId));
    }

    /**
     * Số giây còn lại; null nếu giỏ không tồn tại.
     */
    Long secondsToExpire(String customerId) {
        Long seconds = redis.getExpire(key(customerId));
        return seconds == null || seconds < 0 ? null : seconds;
    }

    static String key(String customerId) {
        return KEY_PREFIX + customerId;
    }
}
