package io.github.tuantha8203.ecommerce.catalog.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class ClockConfig {

    /**
     * Clock là class của JDK, không gắn @Component được, nên tạo bean bằng @Bean.
     * ProductService, ProductImageService lấy thời gian qua đây: test thay được bằng Clock cố định.
     */
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
