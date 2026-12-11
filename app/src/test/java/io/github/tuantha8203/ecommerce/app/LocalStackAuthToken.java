package io.github.tuantha8203.ecommerce.app;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

/**
 * Token cho LocalStack trong test: biến môi trường trước (CI, P73), không có thì đọc .env ở gốc repo (máy dev).
 * KHÔNG BAO GIỜ log giá trị.
 */
final class LocalStackAuthToken {

    private static final String NAME = "LOCALSTACK_AUTH_TOKEN";

    private LocalStackAuthToken() {}

    static String read() {
        String fromEnv = System.getenv(NAME);
        if (fromEnv != null && !fromEnv.isBlank()) {
            return fromEnv.trim();
        }
        // Surefire chạy trong thư mục app/ → .env nằm ở ../.env
        for (Path candidate : List.of(Path.of(".env"), Path.of("../.env"))) {
            Optional<String> token = fromDotEnv(candidate);
            if (token.isPresent()) {
                return token.get();
            }
        }
        throw new IllegalStateException(
                "Thiếu " + NAME
                        + ": điền vào .env ở thư mục gốc repo (xem .env.example) hoặc export biến môi trường. KHÔNG commit token.");
    }

    private static Optional<String> fromDotEnv(Path file) {
        if (!Files.isReadable(file)) {
            return Optional.empty();
        }
        try {
            return Files.readAllLines(file).stream()
                    .map(String::trim)
                    .filter(line -> line.startsWith(NAME + "="))
                    .map(line -> line.substring(NAME.length() + 1).trim().replaceAll("^[\"']|[\"']$", ""))
                    .filter(value -> !value.isEmpty())
                    .findFirst();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
