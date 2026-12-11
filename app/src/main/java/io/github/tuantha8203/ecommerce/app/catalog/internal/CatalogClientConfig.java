package io.github.tuantha8203.ecommerce.app.catalog.internal;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.service.registry.ImportHttpServices;

/**
 * P41: đăng ký CatalogClient vào nhóm HTTP service "catalog". Boot tạo RestClient cho nhóm này từ
 * spring.http.serviceclient.catalog.* (base-url, connect-timeout, read-timeout).
 * P40 dùng RestClient.builder() tĩnh: builder đó nằm ngoài Boot nên không property nào áp vào, và không có timeout.
 */
@Configuration(proxyBeanMethods = false)
@ImportHttpServices(group = CatalogClientConfig.GROUP, types = CatalogClient.class)
class CatalogClientConfig {

    static final String GROUP = "catalog";
}
