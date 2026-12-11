package io.github.tuantha8203.ecommerce.app.shipping;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Benchmark thuần JDK: platform thread vs virtual thread. Mỗi cấu hình chạy 3 lần, báo trung vị.
 * peakPlatform = số platform thread nhiều nhất tồn tại CÙNG LÚC (virtual thread không tính vào đây).
 * Chạy: ./mvnw -pl app -am test -Dtest=ThreadModelBenchmarkTest -DexcludedGroups= -Dsurefire.failIfNoSpecifiedTests=false
 */
@Tag("benchmark")
@DisplayName("Benchmark: platform thread vs virtual thread")
class ThreadModelBenchmarkTest {

    private static final int IO_TASKS = 5_000;
    private static final Duration IO_LATENCY = Duration.ofMillis(50);
    private static final int CPU_TASKS = 200;
    private static final int CORES = Runtime.getRuntime().availableProcessors();
    private static final ThreadMXBean THREADS = ManagementFactory.getThreadMXBean();

    record Row(String name, long medianMillis, int peakPlatformThreads) {}

    @Test
    @DisplayName("I/O-bound: 5.000 tác vụ, mỗi tác vụ chờ 50 ms")
    void ioBound() {
        run(Executors::newVirtualThreadPerTaskExecutor, 500, ThreadModelBenchmarkTest::io); // khởi động JIT

        List<Row> rows = List.of(
                measure(
                        "Platform, pool cố định 100",
                        () -> Executors.newFixedThreadPool(100),
                        IO_TASKS,
                        ThreadModelBenchmarkTest::io),
                measure(
                        "Platform, 1 thread/tác vụ",
                        () -> Executors.newThreadPerTaskExecutor(
                                Thread.ofPlatform().factory()),
                        IO_TASKS,
                        ThreadModelBenchmarkTest::io),
                measure(
                        "Virtual, 1 thread/tác vụ",
                        Executors::newVirtualThreadPerTaskExecutor,
                        IO_TASKS,
                        ThreadModelBenchmarkTest::io),
                measure(
                        "Virtual, chờ trong synchronized",
                        Executors::newVirtualThreadPerTaskExecutor,
                        IO_TASKS,
                        ThreadModelBenchmarkTest::ioInsideSynchronized));
        print("I/O-bound: %d tác vụ × %d ms, %d CPU".formatted(IO_TASKS, IO_LATENCY.toMillis(), CORES), rows);

        assertThat(rows.get(2).medianMillis()).isLessThan(rows.get(0).medianMillis()); // virtual nhanh hơn pool 100
    }

    @Test
    @DisplayName("CPU-bound: 200 tác vụ tính SHA-256")
    void cpuBound() {
        run(() -> Executors.newFixedThreadPool(CORES), 20, ThreadModelBenchmarkTest::cpu); // khởi động JIT

        List<Row> rows = List.of(
                measure(
                        "Platform, pool = số CPU (%d)".formatted(CORES),
                        () -> Executors.newFixedThreadPool(CORES),
                        CPU_TASKS,
                        ThreadModelBenchmarkTest::cpu),
                measure(
                        "Virtual, 1 thread/tác vụ",
                        Executors::newVirtualThreadPerTaskExecutor,
                        CPU_TASKS,
                        ThreadModelBenchmarkTest::cpu));
        print("CPU-bound: %d tác vụ SHA-256, %d CPU".formatted(CPU_TASKS, CORES), rows);
    }

    // ---------------------------------------------------------------- tác vụ

    private static void io() {
        SimulatedNetwork.call(IO_LATENCY);
    }

    /**
     * Mỗi tác vụ một khoá riêng (không tranh chấp): chỉ đo xem chờ trong synchronized có GHIM carrier thread không.
     */
    private static void ioInsideSynchronized() {
        Object lock = new Object();
        synchronized (lock) {
            SimulatedNetwork.call(IO_LATENCY);
        }
    }

    private static void cpu() {
        try {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            byte[] data = new byte[64];
            for (int i = 0; i < 100_000; i++) {
                data = sha.digest(data);
            }
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    // ---------------------------------------------------------------- đo

    private static Row measure(String name, Supplier<ExecutorService> executor, int tasks, Runnable work) {
        long[] millis = new long[3];
        int peak = 0;
        for (int i = 0; i < millis.length; i++) {
            THREADS.resetPeakThreadCount();
            millis[i] = run(executor, tasks, work);
            peak = Math.max(peak, THREADS.getPeakThreadCount());
        }
        Arrays.sort(millis);
        return new Row(name, millis[1], peak);
    }

    /**
     * close() của ExecutorService chờ MỌI tác vụ xong: đo từ lúc nộp việc đến lúc xong hết.
     */
    private static long run(Supplier<ExecutorService> executor, int tasks, Runnable work) {
        long start = System.nanoTime();
        try (ExecutorService pool = executor.get()) {
            for (int i = 0; i < tasks; i++) {
                pool.submit(work);
            }
        }
        return Duration.ofNanos(System.nanoTime() - start).toMillis();
    }

    private static void print(String title, List<Row> rows) {
        List<String> lines = new ArrayList<>();
        lines.add("");
        lines.add("=== " + title + " ===");
        lines.add("%-34s %12s %14s".formatted("Cấu hình", "trung vị", "peakPlatform"));
        rows.forEach(row ->
                lines.add("%-34s %9d ms %14d".formatted(row.name(), row.medianMillis(), row.peakPlatformThreads())));
        System.out.println(String.join(System.lineSeparator(), lines));
    }
}
