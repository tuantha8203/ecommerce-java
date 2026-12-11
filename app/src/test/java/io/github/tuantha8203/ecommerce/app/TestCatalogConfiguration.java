package io.github.tuantha8203.ecommerce.app;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * @Primary: cart, inventory, order nhận bản giả thay cho HttpProductLookup (bean thật vẫn được tạo, chỉ không được dùng).
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestCatalogConfiguration {

    @Bean
    @Primary
    InMemoryProductLookup inMemoryProductLookup() {
        return new InMemoryProductLookup();
    }
}
