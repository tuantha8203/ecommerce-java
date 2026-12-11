package io.github.tuantha8203.ecommerce.catalog;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcBuilderCustomizer;
import org.springframework.context.annotation.Bean;

/**
 * Mọi request của MockMvc (tiêm qua @Autowired) mặc định chạy như ADMIN, ở MỌI luồng.
 * Test CHỨC NĂNG không phải lo đăng nhập. Test PHÂN QUYỀN (SecurityRulesTest) dựng MockMvc riêng, không có mặc định này.
 * Một request muốn chạy khác đi: .with(anonymous()) hoặc .with(user("x").roles("CUSTOMER")) (áp sau, nên thắng).
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestSecurityConfiguration {

    @Bean
    MockMvcBuilderCustomizer actAsAdminByDefault() {
        return builder ->
                builder.defaultRequest(get("/").with(user("test-admin").roles("ADMIN")));
    }
}
