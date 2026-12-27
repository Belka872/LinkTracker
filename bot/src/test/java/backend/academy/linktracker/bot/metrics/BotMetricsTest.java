package backend.academy.linktracker.bot.metrics;

import static org.assertj.core.api.Assertions.assertThat;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

class BotMetricsTest {

    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    private final BotMetrics metrics = new BotMetrics(registry);

    @Test
    void shouldCountCommandRequests() {
        metrics.incrementCommandRequest("/start", "known_command");

        assertThat(registry.find("command_requests_total").counter().count()).isEqualTo(1.0);
        assertThat(registry.find("command_requests_total")
                        .tag("command", "/start")
                        .counter())
                .isNotNull();
        assertThat(registry.find("command_requests_total")
                        .tag("request_type", "known_command")
                        .counter())
                .isNotNull();
    }

    @Test
    void shouldRecordCommandDuration() {
        String result = metrics.timeCommand("telegram_command", "/start", () -> "ok");

        assertThat(result).isEqualTo("ok");
        assertThat(registry.find("command_duration_ms_total").summary().count()).isEqualTo(1);
    }

    @Test
    void shouldCountSentNotifications() {
        metrics.incrementSentNotification();

        assertThat(registry.find("sent_notification_total").counter().count()).isEqualTo(1.0);
    }
}
