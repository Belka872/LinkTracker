package backend.academy.linktracker.scrapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import backend.academy.linktracker.scrapper.client.BotHttpClient;
import backend.academy.linktracker.scrapper.service.FallbackNotificationSender;
import backend.academy.linktracker.scrapper.service.NotificationSender;
import backend.academy.linktracker.scrapper.service.OutboxNotificationSender;
import backend.academy.linktracker.scrapper.service.OutboxService;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class NotificationSenderStrategyTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withBean(BotHttpClient.class, () -> linkUpdate -> {})
            .withBean(OutboxService.class, () -> mock(OutboxService.class))
            .withUserConfiguration(FallbackNotificationSender.class, OutboxNotificationSender.class);

    @Test
    void shouldUseFallbackSenderWhenHttpStrategyIsConfigured() {
        contextRunner.withPropertyValues("app.notifications.strategy=http").run(context -> {
            assertThat(context).hasSingleBean(NotificationSender.class);
            assertThat(context.getBean(NotificationSender.class)).isInstanceOf(FallbackNotificationSender.class);
        });
    }

    @Test
    void shouldUseOutboxSenderWhenKafkaStrategyIsConfigured() {
        contextRunner.withPropertyValues("app.notifications.strategy=kafka").run(context -> {
            assertThat(context).hasSingleBean(NotificationSender.class);
            assertThat(context.getBean(NotificationSender.class)).isInstanceOf(OutboxNotificationSender.class);
        });
    }

    @Test
    void shouldUseOutboxSenderByDefault() {
        contextRunner.run(context -> {
            assertThat(context).hasSingleBean(NotificationSender.class);
            assertThat(context.getBean(NotificationSender.class)).isInstanceOf(OutboxNotificationSender.class);
        });
    }
}
