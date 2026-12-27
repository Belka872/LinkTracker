package backend.academy.linktracker.scrapper.configuration;

import backend.academy.linktracker.scrapper.properties.HttpClientReliabilityProperties;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.core.IntervalFunction;
import io.github.resilience4j.retry.RetryConfig;
import io.github.resilience4j.retry.RetryRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClientResponseException;

@Configuration
@RequiredArgsConstructor
public class ResilienceConfiguration {
    private final HttpClientReliabilityProperties properties;

    @Bean
    public RetryRegistry retryRegistry() {
        return RetryRegistry.of(retryConfig());
    }

    @Bean
    public CircuitBreakerRegistry circuitBreakerRegistry() {
        return CircuitBreakerRegistry.of(circuitBreakerConfig());
    }

    public RetryConfig retryConfig() {
        return RetryConfig.custom()
                .maxAttempts(properties.getRetry().getMaxAttempts())
                .intervalFunction(intervalFunction())
                .retryOnException(this::shouldRetry)
                .build();
    }

    public CircuitBreakerConfig circuitBreakerConfig() {
        var circuitBreaker = properties.getCircuitBreaker();
        return CircuitBreakerConfig.custom()
                .slidingWindowType(CircuitBreakerConfig.SlidingWindowType.COUNT_BASED)
                .slidingWindowSize(circuitBreaker.getSlidingWindowSize())
                .minimumNumberOfCalls(circuitBreaker.getMinimumNumberOfCalls())
                .failureRateThreshold(circuitBreaker.getFailureRateThreshold())
                .permittedNumberOfCallsInHalfOpenState(circuitBreaker.getPermittedNumberOfCallsInHalfOpenState())
                .waitDurationInOpenState(circuitBreaker.getWaitDurationInOpenState())
                .build();
    }

    private IntervalFunction intervalFunction() {
        var retry = properties.getRetry();
        return switch (retry.getBackoffStrategy()) {
            case CONSTANT -> IntervalFunction.of(retry.getWaitDuration());
            case EXPONENTIAL ->
                IntervalFunction.ofExponentialBackoff(retry.getWaitDuration(), retry.getExponentialMultiplier());
        };
    }

    private boolean shouldRetry(Throwable throwable) {
        if (throwable instanceof RestClientResponseException responseException) {
            return properties
                    .getRetry()
                    .getRetryableStatuses()
                    .contains(responseException.getStatusCode().value());
        }
        return false;
    }
}
