package io.github.tuantha8203.ecommerce.catalog;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.localstack.LocalStackContainer;
import org.testcontainers.mongodb.MongoDBContainer;
import org.testcontainers.utility.DockerImageName;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;

/**
 * MongoDB, Redis, S3 dùng một lần cho test, cùng image với docker-compose.yaml.
 * @ServiceConnection đè spring.mongodb.* và spring.data.redis.*; LocalStack tự đăng ký storage.s3.*.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    static final DockerImageName LOCALSTACK_IMAGE = DockerImageName.parse("localstack/localstack:2026.08.0");

    public static final String BUCKET = "ecommerce-product-images";

    @Bean
    @ServiceConnection
    MongoDBContainer mongoContainer() {
        return new MongoDBContainer(DockerImageName.parse("mongo:8.0"));
    }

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

    @Bean
    DynamicPropertyRegistrar storageProperties(LocalStackContainer localStack) {
        localStack.start();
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
