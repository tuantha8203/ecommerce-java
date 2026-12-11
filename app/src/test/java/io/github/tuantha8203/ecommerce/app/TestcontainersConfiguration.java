package io.github.tuantha8203.ecommerce.app;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.localstack.LocalStackContainer;
import org.testcontainers.mongodb.MongoDBContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;

/**
 * Database và S3 dùng một lần cho test. Spring khởi động container khi tạo context
 * và dừng khi context đóng. @ServiceConnection tự trỏ cấu hình kết nối vào container,
 * đè lên spring.datasource.*, spring.mongodb.*, spring.data.redis.* trong application.yaml.
 * LocalStack không có @ServiceConnection: tự đăng ký storage.s3.* bằng DynamicPropertyRegistrar.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    /**
     * Cùng image với docker-compose.yaml: test chạy trên đúng phiên bản database của dev.
     */
    static final DockerImageName POSTGRES_IMAGE = DockerImageName.parse("postgres:18-alpine");

    /**
     * Cùng tag với compose.yaml. Bản hợp nhất: cần LOCALSTACK_AUTH_TOKEN.
     */
    static final DockerImageName LOCALSTACK_IMAGE = DockerImageName.parse("localstack/localstack:2026.08.0");

    public static final String BUCKET = "ecommerce-product-images";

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

    @Bean
    LocalStackContainer localStackContainer() {
        return new LocalStackContainer(LOCALSTACK_IMAGE)
                .withEnv("LOCALSTACK_AUTH_TOKEN", LocalStackAuthToken.read())
                .withEnv("SERVICES", "s3")
                .withEnv("S3_SKIP_SIGNATURE_VALIDATION", "0");
    }

    /**
     * Tạo bucket (việc của Terraform/init script ngoài đời) rồi trỏ storage.s3.* vào container.
     */
    @Bean
    DynamicPropertyRegistrar storageProperties(LocalStackContainer localStack) {
        localStack.start(); // đã chạy thì không làm gì
        try (S3Client s3 = S3Client.builder()
                .endpointOverride(localStack.getEndpoint())
                .region(Region.of(localStack.getRegion()))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(localStack.getAccessKey(), localStack.getSecretKey())))
                .forcePathStyle(true)
                .build()) {
            s3.createBucket(request -> request.bucket(BUCKET));
        }
        return registry -> {
            registry.add("storage.s3.endpoint", () -> localStack.getEndpoint().toString());
            registry.add("storage.s3.region", localStack::getRegion);
            registry.add("storage.s3.access-key", localStack::getAccessKey);
            registry.add("storage.s3.secret-key", localStack::getSecretKey);
            registry.add("storage.s3.public-base-url", () -> localStack.getEndpoint() + "/" + BUCKET);
        };
    }
}
