package io.github.tuantha8203.ecommerce.app.shared.web;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    static final String BEARER_AUTH = "bearerAuth";

    @Bean
    OpenAPI ecommerceOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Ecommerce Java API")
                        .version("v1")
                        .description("""
                            API của hệ thống Ecommerce Java.

                            Mọi lỗi trả về theo chuẩn **Problem Details (RFC 9457)**, \
                            `Content-Type: application/problem+json`.

                            Đăng nhập: lấy access token từ Keycloak (realm `ecommerce`, client `ecommerce-cli`) rồi bấm **Authorize**. \
                            401 = thiếu/sai/hết hạn token, 403 = không đủ quyền.\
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
