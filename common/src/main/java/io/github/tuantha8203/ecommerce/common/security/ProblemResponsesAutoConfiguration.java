package io.github.tuantha8203.ecommerce.common.security;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;
import tools.jackson.databind.json.JsonMapper;

/**
 * Bean ProblemResponses cho SecurityFilterChain của mỗi service (401/403 theo Problem Details).
 */
@AutoConfiguration
public class ProblemResponsesAutoConfiguration {

    @Bean
    ProblemResponses problemResponses(JsonMapper json) {
        return new ProblemResponses(json);
    }
}
