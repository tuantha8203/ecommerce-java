/**
 * Cấu hình hạ tầng dùng chung: bean java.time.Clock, bật @Scheduled + ShedLock (LockProvider trên PostgreSQL).
 * Module khác nhận java.time.Clock qua DI và dùng annotation của Spring/ShedLock: đó là type của thư viện,
 * không phải type của module này, nên không ai phụ thuộc vào config, và config cũng không phụ thuộc ai.
 */
@ApplicationModule(
        displayName = "Configuration",
        allowedDependencies = {})
package io.github.tuantha8203.ecommerce.app.config;

import org.springframework.modulith.ApplicationModule;
