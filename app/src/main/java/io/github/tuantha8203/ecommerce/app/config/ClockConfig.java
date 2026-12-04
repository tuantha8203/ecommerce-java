package io.github.tuantha8203.ecommerce.app.config;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ClockConfig {

    /**
     * Clock là class của JDK, không gắn @Component được, nên tạo bean bằng @Bean.
     */
    @Bean
    Clock clock() {
        return Clock.systemDefaultZone();
    }
}