package backend.academy.linktracker.scrapper.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.DistributionSummary;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ScrapperMetrics {
    private static final String API_REQUESTS = "api_requests_total";
    private static final String REQUEST_DURATION = "request_duration_ms_total";
    private static final double[] DURATION_BUCKETS_MS = {10, 25, 50, 100, 250, 500, 1000, 2500, 5000, 10000};

    private final MeterRegistry registry;

    public void incrementApiRequest(String source) {
        Counter.builder(API_REQUESTS)
                .description("Incoming API requests")
                .tag("source", normalize(source))
                .register(registry)
                .increment();
    }

    public <T> T timeRequest(String scope, String scopeType, Supplier<T> action) {
        long startedAt = System.nanoTime();
        try {
            return action.get();
        } finally {
            recordDuration(scope, scopeType, (System.nanoTime() - startedAt) / 1_000_000.0);
        }
    }

    public void recordDuration(String scope, String scopeType, double elapsedMs) {
        DistributionSummary.builder(REQUEST_DURATION)
                .description("Scrapper operation duration in milliseconds")
                .baseUnit("milliseconds")
                .serviceLevelObjectives(DURATION_BUCKETS_MS)
                .tag("scope", normalize(scope))
                .tag("scope_type", normalize(scopeType))
                .register(registry)
                .record(elapsedMs);
    }

    private static String normalize(String value) {
        if (StringUtils.isBlank(value)) {
            return "unknown";
        }
        return value.trim().toLowerCase();
    }
}
