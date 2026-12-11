package io.github.tuantha8203.ecommerce.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * P42: API Gateway. Client chỉ biết một địa chỉ (:8000); gateway định tuyến tới catalog-service (:8081)
 * và monolith (:8080), kiểm JWT tại cổng. Chạy trên WebFlux (Netty), không phải Tomcat.
 */
@SpringBootApplication
public class GatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(GatewayApplication.class, args);
    }
}
