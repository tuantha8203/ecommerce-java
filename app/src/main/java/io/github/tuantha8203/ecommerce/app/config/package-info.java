/**
 * Cấu hình hạ tầng dùng chung (bean java.time.Clock).
 * Module khác nhận java.time.Clock qua DI: đó là type của JDK, không phải type của module này,
 * nên không ai phụ thuộc vào config, và config cũng không phụ thuộc ai.
 */
@ApplicationModule(displayName = "Configuration", allowedDependencies = {})
package io.github.tuantha8203.ecommerce.app.config;

import org.springframework.modulith.ApplicationModule;