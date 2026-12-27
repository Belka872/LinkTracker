package backend.academy.linktracker.scrapper;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import backend.academy.linktracker.scrapper.client.BotHttpClient;
import backend.academy.linktracker.scrapper.dto.LinkUpdate;
import backend.academy.linktracker.scrapper.service.FallbackNotificationSender;
import backend.academy.linktracker.scrapper.service.OutboxService;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;

class NotificationFallbackTest {

    @Test
    void shouldQueueKafkaFallbackWhenHttpNotificationFails() {
        List<RuntimeException> failures = List.of(
                new ResourceAccessException("bot unavailable"),
                CallNotPermittedException.createCallNotPermittedException(CircuitBreaker.ofDefaults("bot")),
                new HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR));

        for (RuntimeException failure : failures) {
            BotHttpClient botHttpClient = mock(BotHttpClient.class);
            OutboxService outboxService = mock(OutboxService.class);
            LinkUpdate update = update();
            doThrow(failure).when(botHttpClient).sendUpdate(update);
            when(outboxService.enqueue(update)).thenReturn(UUID.randomUUID());
            FallbackNotificationSender sender = new FallbackNotificationSender(botHttpClient, outboxService);

            assertThatCode(() -> sender.sendLinkUpdate(update)).doesNotThrowAnyException();

            verify(botHttpClient).sendUpdate(update);
            verify(outboxService).enqueue(update);
        }
    }

    @Test
    void shouldNotUseKafkaFallbackWhenHttpNotificationSucceeds() {
        BotHttpClient botHttpClient = mock(BotHttpClient.class);
        OutboxService outboxService = mock(OutboxService.class);
        LinkUpdate update = update();
        FallbackNotificationSender sender = new FallbackNotificationSender(botHttpClient, outboxService);

        sender.sendLinkUpdate(update);

        verify(botHttpClient).sendUpdate(update);
        verifyNoInteractions(outboxService);
    }

    private static LinkUpdate update() {
        return new LinkUpdate(
                1L, URI.create("https://github.com/octocat/Hello-World"), "updated", "octocat", List.of(1L));
    }
}
