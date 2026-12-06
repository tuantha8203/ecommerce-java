package io.github.tuantha8203.ecommerce.app.shared.web;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    OpenAPI ecommerceOpenApi() {
        return new OpenAPI().info(new Info().title("Ecommerce Java API").version("v1").description("""
                API của hệ thống Ecommerce Java.
                
                Mọi lỗi trả về theo chuẩn **Problem Details (RFC 9457)**, \
                `Content-Type: application/problem+json`.""").contact(new Contact().name("tuantha8203").url("https://github.com/tuantha8203/ecommerce-java")));
    }
}