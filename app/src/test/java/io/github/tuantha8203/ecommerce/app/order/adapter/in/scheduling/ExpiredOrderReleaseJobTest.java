package io.github.tuantha8203.ecommerce.app.order.adapter.in.scheduling;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.tuantha8203.ecommerce.app.IntegrationTest;
import io.github.tuantha8203.ecommerce.app.order.application.port.in.ReleaseExpiredOrdersUseCase;
import io.github.tuantha8203.ecommerce.app.order.application.port.in.ReleaseExpiredOrdersUseCase.ReleaseResult;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;
import net.javacrumbs.shedlock.core.LockConfiguration;
import net.javacrumbs.shedlock.core.LockProvider;
import net.javacrumbs.shedlock.core.SimpleLock;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Đơn và tồn kho được thêm thẳng bằng SQL: cách duy nhất để có created_at trong quá khứ.
 * Sản phẩm là id ngẫu nhiên: stock_items và order_items không có FK sang products (MongoDB).
 */
@IntegrationTest
@DisplayName("Job nhả hàng giữ quá 15 phút")
class ExpiredOrderReleaseJobTest {

    @Autowired
    ExpiredOrderReleaseJob job;

    @Autowired
    ReleaseExpiredOrdersUseCase releaser;

    @Autowired
    LockProvider lockProvider;

    @Autowired
    JdbcClient jdbc;

    long productId;
    final List<Long> orderIds = new ArrayList<>();

    @BeforeEach
    void pickProduct() {
        productId = randomProductId();
    }

    @AfterEach
    void cleanUp() {
        orderIds.forEach(id -> {
            jdbc.sql("delete from order_items where order_id = :id")
                    .param("id", id)
                    .update();
            jdbc.sql("delete from orders where id = :id").param("id", id).update();
        });
        jdbc.sql("delete from stock_items where product_id = :id")
                .param("id", productId)
                .update();
    }

    @Test
    @DisplayName("chỉ huỷ đơn PENDING quá 15 phút; trả đúng số hàng đã giữ về kho")
    void releasesOnlyExpiredPendingOrders() {
        stock(4, 6); // 3 đơn × 2 cái đang giữ
        Long expired = order("PENDING", 20);
        Long fresh = order("PENDING", 5);
        Long paid = order("PAID", 20); // đã thanh toán: hàng vẫn giữ tới lúc giao, không được nhả

        ReleaseResult result = releaser.releaseExpired();

        assertThat(result.cancelled()).isGreaterThanOrEqualTo(1);
        assertThat(status(expired)).isEqualTo("CANCELLED");
        assertThat(status(fresh)).isEqualTo("PENDING");
        assertThat(status(paid)).isEqualTo("PAID");
        assertThat(stock()).containsExactly(6, 4); // available, reserved
    }

    @Test
    @DisplayName(
            "2 lượt chạy song song KHÔNG có khoá: mỗi đơn chỉ huỷ một lần, hàng chỉ trả một lần, không đơn nào bị gắn"
                    + " lỗi oan")
    void concurrentRunsWithoutLockStillReleaseOnce() throws Exception {
        stock(0, 10);
        for (int i = 0; i < 5; i++) {
            order("PENDING", 20);
        }

        CountDownLatch start = new CountDownLatch(1);
        List<Future<ReleaseResult>> runs = new ArrayList<>();
        try (ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor()) { // P32
            for (int i = 0; i < 2; i++) {
                runs.add(pool.submit(() -> {
                    start.await();
                    return releaser.releaseExpired(); // gọi thẳng use case: KHÔNG qua ShedLock
                }));
            }
            start.countDown();
        }

        int cancelled = 0;
        for (Future<ReleaseResult> run : runs) {
            cancelled += run.get().cancelled();
        }
        assertThat(cancelled).isEqualTo(5);
        assertThat(orderIds).allSatisfy(id -> assertThat(status(id)).isEqualTo("CANCELLED"));
        assertThat(stock()).containsExactly(10, 0); // trả 2 lần thì đã là (20, -10) → vi phạm check constraint
        assertThat(markedFailed())
                .isZero(); // bên đến sau có thể gặp lỗi "chỉ đang giữ 0", nhưng không được gắn nhãn đơn đã huỷ
    }

    @Test
    @DisplayName("instance khác đang giữ khoá: job bỏ qua lượt; nhả khoá thì chạy; chạy xong còn giữ khoá thêm"
            + " lockAtLeastFor")
    void jobRespectsTheLock() {
        stock(0, 2);
        Long expired = order("PENDING", 20);

        SimpleLock otherInstance = lockProvider.lock(lockConfig()).orElseThrow(); // giả làm instance khác đang chạy job
        job.run();
        assertThat(status(expired)).as("đang bị khoá → bỏ qua lượt").isEqualTo("PENDING");

        otherInstance.unlock();
        job.run();
        assertThat(status(expired)).isEqualTo("CANCELLED");

        // Job xong trong vài ms nhưng khoá còn tới 30s: tick của instance khác trong lúc này sẽ bị bỏ qua
        assertThat(lockProvider.lock(lockConfig())).isEmpty();
    }

    @Test
    @DisplayName("đơn 'độc' (kho lệch, không huỷ được): đánh dấu lỗi, đơn khác vẫn được huỷ, lượt sau không thử lại")
    void poisonOrderIsMarkedAndNotRetried() {
        stock(3, 0); // kho KHÔNG giữ gì cho đơn này: giống đơn #20 trên database dev
        Long poison = order("PENDING", 30); // cũ nhất → đứng đầu lô
        Long healthy = order("PENDING", 20, randomProductId()); // sản phẩm không quản lý kho: huỷ luôn thành công

        ReleaseResult first = releaser.releaseExpired();

        assertThat(first.failed()).isGreaterThanOrEqualTo(1);
        assertThat(status(healthy)).isEqualTo("CANCELLED");
        assertThat(status(poison)).isEqualTo("PENDING"); // huỷ thất bại → rollback, hàng kho không đổi
        assertThat(stock()).containsExactly(3, 0);
        assertThat(expiryError(poison)).contains("chỉ đang giữ 0");

        assertThat(releaser.releaseExpired().found())
                .as("đơn đã đánh dấu không còn được lấy ra")
                .isZero();
    }

    // ---------------------------------------------------------------- dữ liệu

    private static long randomProductId() {
        return ThreadLocalRandom.current().nextLong(900_000_000L, 999_999_999L);
    }

    private void stock(int available, int reserved) {
        jdbc.sql("insert into stock_items (product_id, available, reserved) values (:id, :available, :reserved)")
                .param("id", productId)
                .param("available", available)
                .param("reserved", reserved)
                .update();
    }

    private Long order(String status, int ageMinutes) {
        return order(status, ageMinutes, productId);
    }

    /**
     * Đơn 1 dòng: 2 × 100.000 đ, tạo cách đây ageMinutes phút.
     */
    private Long order(String status, int ageMinutes, long product) {
        Long id = jdbc.sql("""
            insert into orders (customer_email, total_amount, currency, status, created_at)
            values ('p33-job@example.com', 200000, 'VND', :status, now() - make_interval(mins => :age))
            returning id\
            """)
                .param("status", status)
                .param("age", ageMinutes)
                .query(Long.class)
                .single();
        jdbc.sql("insert into order_items (order_id, product_id, sku, unit_price, quantity) values (:order,"
                        + " :product, 'P33-SKU', 100000, 2)")
                .param("order", id)
                .param("product", product)
                .update();
        orderIds.add(id);
        return id;
    }

    private String status(Long orderId) {
        return jdbc.sql("select status from orders where id = :id")
                .param("id", orderId)
                .query(String.class)
                .single();
    }

    private String expiryError(Long orderId) {
        return jdbc.sql("select expiry_error from orders where id = :id")
                .param("id", orderId)
                .query(String.class)
                .single();
    }

    private long markedFailed() {
        return jdbc.sql("select count(*) from orders where id in (:ids) and expiry_failed_at is not null")
                .param("ids", orderIds)
                .query(Long.class)
                .single();
    }

    private List<Integer> stock() {
        return jdbc.sql("select available, reserved from stock_items where product_id = :id")
                .param("id", productId)
                .query((rs, row) -> List.of(rs.getInt("available"), rs.getInt("reserved")))
                .single();
    }

    private static LockConfiguration lockConfig() {
        return new LockConfiguration(
                Instant.now(), ExpiredOrderReleaseJob.LOCK_NAME, Duration.ofMinutes(1), Duration.ZERO);
    }
}
