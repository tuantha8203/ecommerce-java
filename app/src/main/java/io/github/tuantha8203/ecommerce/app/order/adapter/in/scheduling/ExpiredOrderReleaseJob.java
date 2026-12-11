package io.github.tuantha8203.ecommerce.app.order.adapter.in.scheduling;

import io.github.tuantha8203.ecommerce.app.order.application.port.in.ReleaseExpiredOrdersUseCase;
import io.github.tuantha8203.ecommerce.app.order.application.port.in.ReleaseExpiredOrdersUseCase.ReleaseResult;
import net.javacrumbs.shedlock.core.LockAssert;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Adapter VÀO (driving adapter), giống controller: thay vì HTTP request, "người gọi" là đồng hồ.
 * Chỉ lo lịch và khoá; việc nghiệp vụ nằm trong use case.
 * Method phải public và class không final: ShedLock bọc nó bằng proxy.
 */
@Component
class ExpiredOrderReleaseJob {

    static final String LOCK_NAME = "releaseExpiredOrders";

    private static final Logger log = LoggerFactory.getLogger(ExpiredOrderReleaseJob.class);

    private final ReleaseExpiredOrdersUseCase useCase;
    /**
     * Để log cho thấy instance nào chạy (DoD: 2 instance trên 2 cổng).
     */
    private final String instance;

    ExpiredOrderReleaseJob(ReleaseExpiredOrdersUseCase useCase, @Value("${server.port:8080}") int port) {
        this.useCase = useCase;
        this.instance = String.valueOf(port);
    }

    @Scheduled(cron = "${orders.expiry.cron:0 * * * * *}")
    @SchedulerLock(
            name = LOCK_NAME,
            lockAtLeastFor = "${orders.expiry.lock-at-least-for:PT30S}",
            lockAtMostFor = "${orders.expiry.lock-at-most-for:PT5M}")
    public void run() {
        LockAssert.assertLocked(); // quên @SchedulerLock hay proxy không bọc được → ném lỗi ngay, không lặng lẽ chạy
        // không khoá
        ReleaseResult result = useCase.releaseExpired();
        log.info(
                "[{}] Nhả hàng giữ quá hạn: tìm thấy {}, đã huỷ {}, bỏ qua {}, lỗi {}",
                instance,
                result.found(),
                result.cancelled(),
                result.skipped(),
                result.failed());
    }
}
