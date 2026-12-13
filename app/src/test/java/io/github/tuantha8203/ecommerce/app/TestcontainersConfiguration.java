package io.github.tuantha8203.ecommerce.app;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.mongodb.MongoDBContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Database dùng một lần cho test. Spring khởi động container khi tạo context và dừng khi context đóng.
 * @ServiceConnection tự trỏ cấu hình kết nối vào container, đè lên spring.datasource.* và spring.data.redis.*.
 * P40: MongoDB và LocalStack đã đi theo catalog-service; monolith chỉ còn PostgreSQL và Redis.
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
     * Redis không có module Testcontainers riêng: GenericContainer + @ServiceConnection(name = "redis").
     * Container test không đặt mật khẩu; connection details từ container thay thế toàn bộ spring.data.redis.*.
     */
    @Bean
    @ServiceConnection(name = "redis")
    GenericContainer<?> redisContainer() {
        return new GenericContainer<>(DockerImageName.parse("redis:8-alpine")).withExposedPorts(6379);
    }

    /**
     * P44: Kafka thật (apache/kafka, KRaft), cùng image với docker-compose. Mọi integration test đều có Kafka:
     * publisher gửi thật sau commit, listener nhận thật. @ServiceConnection đè spring.kafka.bootstrap-servers.
     */
    @Bean
    @ServiceConnection
    KafkaContainer kafka() {
        return new KafkaContainer(DockerImageName.parse("apache/kafka:4.2.0"));
    }

    /** P49: read model lịch sử đơn. @ServiceConnection đè spring.mongodb.uri. */
    @Bean
    @ServiceConnection
    MongoDBContainer mongoDbContainer() {
        return new MongoDBContainer(DockerImageName.parse("mongo:8.0"));
    }
}
