package io.github.tuantha8203.ecommerce.app.config;

import javax.sql.DataSource;
import net.javacrumbs.shedlock.core.LockProvider;
import net.javacrumbs.shedlock.provider.jdbctemplate.JdbcTemplateLockProvider;
import net.javacrumbs.shedlock.spring.annotation.EnableSchedulerLock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * P33: bật @Scheduled và ShedLock.
 * PROXY_METHOD (mặc định): ShedLock bọc chính method @SchedulerLock bằng AOP proxy → khoá áp dụng cả khi gọi trực tiếp (test).
 * defaultLockAtMostFor: lưới an toàn cho job không tự khai báo; instance giữ khoá chết thì sau mức này người khác giành được.
 */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@EnableSchedulerLock(defaultLockAtMostFor = "PT10M")
class SchedulingConfig {

    /**
     * usingDbTime: mọi instance so lock_until với đồng hồ của DATABASE, không phụ thuộc đồng hồ từng máy có lệch nhau không.
     */
    @Bean
    LockProvider lockProvider(DataSource dataSource) {
        return new JdbcTemplateLockProvider(JdbcTemplateLockProvider.Configuration.builder()
                .withJdbcTemplate(new JdbcTemplate(dataSource))
                .usingDbTime()
                .build());
    }
}
