package io.github.tuantha8203.ecommerce.app.config;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.tuantha8203.ecommerce.app.IntegrationTest;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import net.javacrumbs.shedlock.core.LockConfiguration;
import net.javacrumbs.shedlock.core.LockProvider;
import net.javacrumbs.shedlock.core.SimpleLock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Cơ chế khoá, tách khỏi job: giành, bị từ chối, nhả, hết hạn. Mỗi test một tên khoá riêng.
 */
@IntegrationTest
@DisplayName("ShedLock: khoá là một dòng trong PostgreSQL")
class ShedLockTest {

    @Autowired
    LockProvider lockProvider;

    @Autowired
    JdbcClient jdbc;

    @Test
    @DisplayName("đang có người giữ: lần giành thứ hai nhận 0 dòng → thất bại; nhả ra thì giành lại được")
    void onlyOneHolderAtATime() {
        String name = "p33-test-" + UUID.randomUUID();

        SimpleLock first =
                lockProvider.lock(config(name, Duration.ofMinutes(1))).orElseThrow();
        assertThat(lockProvider.lock(config(name, Duration.ofMinutes(1)))).isEmpty();
        assertThat(jdbc.sql("select locked_by from shedlock where name = :name")
                        .param("name", name)
                        .query(String.class)
                        .single())
                .isNotBlank(); // tên máy của người đang giữ

        first.unlock();
        Optional<SimpleLock> again = lockProvider.lock(config(name, Duration.ofMinutes(1)));
        assertThat(again).isPresent();
        again.get().unlock();
    }

    @Test
    @DisplayName("người giữ 'chết' không kịp nhả: hết lockAtMostFor thì người khác giành được")
    void lockExpiresAfterLockAtMostFor() throws InterruptedException {
        String name = "p33-test-" + UUID.randomUUID();

        assertThat(lockProvider.lock(config(name, Duration.ofMillis(500))))
                .isPresent(); // cố ý KHÔNG unlock: giả lập instance chết
        assertThat(lockProvider.lock(config(name, Duration.ofMillis(500)))).isEmpty();

        Thread.sleep(1_000);
        Optional<SimpleLock> taken = lockProvider.lock(config(name, Duration.ofMinutes(1)));
        assertThat(taken).isPresent();
        taken.get().unlock();
    }

    private static LockConfiguration config(String name, Duration lockAtMostFor) {
        return new LockConfiguration(Instant.now(), name, lockAtMostFor, Duration.ZERO);
    }
}
