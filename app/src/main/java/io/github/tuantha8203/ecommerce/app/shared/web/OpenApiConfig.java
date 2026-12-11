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

    static final String BASIC_AUTH = "basicAuth";

    @Bean
    OpenAPI ecommerceOpenApi() {
        return new OpenAPI().info(new Info().title("Ecommerce Java API").version("v1").description("""
                API của hệ thống Ecommerce Java.
                
                Mọi lỗi trả về theo chuẩn **Problem Details (RFC 9457)**, \
                `Content-Type: application/problem+json`.
                
                Đăng nhập (P35, tạm thời): HTTP Basic với user `admin` hoặc `customer`. \
                401 = chưa đăng nhập hoặc sai mật khẩu, 403 = không đủ quyền.""").contact(new Contact().name("tuantha8203").url("https://github.com/tuantha8203/ecommerce-java"))).components(new Components().addSecuritySchemes(BASIC_AUTH, new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("basic"))).addSecurityItem(new SecurityRequirement().addList(BASIC_AUTH));
    }
}