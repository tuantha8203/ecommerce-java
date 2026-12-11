package io.github.tuantha8203.ecommerce.catalog.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class OpenApiConfig {

    static final String BEARER_AUTH = "bearerAuth";

    @Bean
    OpenAPI catalogOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Catalog Service API")
                        .version("v1")
                        .description("""
                            Sản phẩm, danh mục, đánh giá, tìm kiếm, ảnh. Tách khỏi monolith ở P40 (Strangler Fig).

                            Mọi lỗi trả về theo chuẩn **Problem Details (RFC 9457)**, \
                            `Content-Type: application/problem+json`.

                            Đọc: công khai. Ghi: access token Keycloak có role ADMIN (realm `ecommerce`), bấm **Authorize**.\
                            """)
                        .contact(
                                new Contact().name("tuantha8203").url("https://github.com/tuantha8203/ecommerce-java")))
                .components(new Components()
                        .addSecuritySchemes(
                                BEARER_AUTH,
                                new SecurityScheme()
                                        .type(SecurityScheme.Type.HTTP)
                                        .scheme("bearer")
                                        .bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER_AUTH));
    }
}
