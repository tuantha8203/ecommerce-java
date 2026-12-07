package io.github.tuantha8203.ecommerce.app;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.mongodb.MongoDBContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Database dùng một lần cho test. Spring khởi động container khi tạo context
 * và dừng khi context đóng. @ServiceConnection tự trỏ cấu hình kết nối vào container,
 * đè lên spring.datasource.*, spring.mongodb.*, spring.data.redis.* trong application.yaml.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    /**
     * Cùng image với docker-compose.yaml: test chạy trên đúng phiên bản database của dev.
     */
    static final DockerImageName POSTGRES_IMAGE = DockerImageName.parse("postgres:18-alpine");

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgresContainer() {
        return new PostgreSQLContainer(POSTGRES_IMAGE);
    }

    /**
     * Cùng image với docker-compose.yaml. MongoDBContainer khởi động dạng replica set một node.
     */
    @Bean
    @ServiceConnection
    MongoDBContainer mongoContainer() {
        return new MongoDBContainer(DockerImageName.parse("mongo:8.0"));
    }

    /**
     * Redis không có module Testcontainers riêng: GenericContainer + @ServiceConnection(name = "redis").
     * Container test không đặt mật khẩu; connection details từ container thay thế toàn bộ spring.data.redis.*.
     */
    @Bean
    @ServiceConnection(name = "redis")
    GenericContainer<?> redisContainer() {
        return new GenericContainer<>(DockerImageName.parse("redis:8-alpine")).withExposedPorts(6379);
    }
}