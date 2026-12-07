package io.github.tuantha8203.ecommerce.app;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import org.testcontainers.mongodb.MongoDBContainer;

/**
 * PostgreSQL dùng một lần cho test. Spring khởi động container khi tạo context
 * và dừng khi context đóng. @ServiceConnection tự trỏ DataSource vào container,
 * đè lên spring.datasource.* trong application.yaml.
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
}