package io.github.tuantha8203.ecommerce.app.catalog.internal;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration(proxyBeanMethods = false)
class CatalogClientConfig {

    /**
     * RestClient riêng cho catalog-service. P40 CHƯA có timeout hay retry:
     * catalog-service chậm thì request của giỏ hàng cũng chậm theo. P41 thêm timeout để lỗi rõ ràng thay vì treo.
     */
    @Bean
    RestClient catalogRestClient(@Value("${catalog.base-url}") String baseUrl) {
        return RestClient.builder().baseUrl(baseUrl).build();
    }
}
