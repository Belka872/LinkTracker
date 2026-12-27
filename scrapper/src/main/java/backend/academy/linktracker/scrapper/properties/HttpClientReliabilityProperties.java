package backend.academy.linktracker.scrapper.properties;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.Duration;
import java.util.Set;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@ConfigurationProperties(prefix = "app.http-client")
@Validated
@Getter
@Setter
public class HttpClientReliabilityProperties {
    @NotNull
    private Duration connectTimeout = Duration.ofSeconds(1);

    @NotNull
    private Duration readTimeout = Duration.ofSeconds(3);

    @Valid
    private Retry retry = new Retry();

    @Valid
    private CircuitBreaker circuitBreaker = new CircuitBreaker();

    @Getter
    @Setter
    public static class Retry {
        @Positive
        private int maxAttempts = 3;

        @NotNull
        private Duration waitDuration = Duration.ofMillis(200);

        @NotEmpty
        private Set<Integer> retryableStatuses = Set.of(500, 502, 503, 504);

        @NotNull
        private BackoffStrategy backoffStrategy = BackoffStrategy.CONSTANT;

        @DecimalMin("1.0")
        private double exponentialMultiplier = 2.0;
    }

    public enum BackoffStrategy {
        CONSTANT,
        EXPONENTIAL
    }

    @Getter
    @Setter
    public static class CircuitBreaker {
        @Positive
        private int slidingWindowSize = 10;

        @Positive
        private int minimumNumberOfCalls = 5;

        @DecimalMin("1.0")
        @DecimalMax("100.0")
        private float failureRateThreshold = 75;

        @Positive
        private int permittedNumberOfCallsInHalfOpenState = 5;

        @NotNull
        private Duration waitDurationInOpenState = Duration.ofSeconds(30);
    }
}
