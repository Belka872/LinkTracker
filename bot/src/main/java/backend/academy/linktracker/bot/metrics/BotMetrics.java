package backend.academy.linktracker.bot.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.DistributionSummary;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class BotMetrics {
    private static final String COMMAND_REQUESTS = "command_requests_total";
    private static final String COMMAND_DURATION = "command_duration_ms_total";
    private static final String SENT_NOTIFICATIONS = "sent_notification_total";
    private static final double[] DURATION_BUCKETS_MS = {10, 25, 50, 100, 250, 500, 1000, 2500, 5000, 10000};

    private final MeterRegistry registry;

    public void incrementCommandRequest(String command, String requestType) {
        Counter.builder(COMMAND_REQUESTS)
                .description("Processed Telegram command requests")
                .tag("command", normalize(command))
                .tag("request_type", normalize(requestType))
                .register(registry)
                .increment();
    }

    public <T> T timeCommand(String scope, String scopeType, Supplier<T> action) {
        long startedAt = System.nanoTime();
        try {
            return action.get();
        } finally {
            double elapsedMs = (System.nanoTime() - startedAt) / 1_000_000.0;
            DistributionSummary.builder(COMMAND_DURATION)
                    .description("Bot operation duration in milliseconds")
                    .baseUnit("milliseconds")
                    .serviceLevelObjectives(DURATION_BUCKETS_MS)
                    .tag("scope", normalize(scope))
                    .tag("scope_type", normalize(scopeType))
                    .register(registry)
                    .record(elapsedMs);
        }
    }

    public void incrementSentNotification() {
        Counter.builder(SENT_NOTIFICATIONS)
                .description("Successfully sent link update notifications")
                .register(registry)
                .increment();
    }

    private static String normalize(String value) {
        if (StringUtils.isBlank(value)) {
            return "unknown";
        }
        return value.trim().toLowerCase();
    }
}
