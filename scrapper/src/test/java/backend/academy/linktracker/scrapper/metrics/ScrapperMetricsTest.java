package backend.academy.linktracker.scrapper.metrics;

import static org.assertj.core.api.Assertions.assertThat;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

class ScrapperMetricsTest {

    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    private final ScrapperMetrics metrics = new ScrapperMetrics(registry);

    @Test
    void shouldCountApiRequests() {
        metrics.incrementApiRequest("bot");

        assertThat(registry.find("api_requests_total")
                        .tag("source", "bot")
                        .counter()
                        .count())
                .isEqualTo(1.0);
    }

    @Test
    void shouldRecordRequestDuration() {
        String result = metrics.timeRequest("external_source", "github", () -> "ok");

        assertThat(result).isEqualTo("ok");
        assertThat(registry.find("request_duration_ms_total").summary().count()).isEqualTo(1);
    }
}
