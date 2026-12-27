package backend.academy.linktracker.scrapper.service;

import backend.academy.linktracker.scrapper.client.BotHttpClient;
import backend.academy.linktracker.scrapper.dto.LinkUpdate;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientResponseException;

@Service
@RequiredArgsConstructor
@Slf4j
@ConditionalOnProperty(prefix = "app.notifications", name = "strategy", havingValue = "http")
public class FallbackNotificationSender implements NotificationSender {
    private final BotHttpClient botHttpClient;
    private final OutboxService outboxService;

    @Override
    public void sendLinkUpdate(LinkUpdate update) {
        try {
            botHttpClient.sendUpdate(update);
        } catch (ResourceAccessException | CallNotPermittedException e) {
            enqueueFallback(update, e);
        } catch (RestClientResponseException e) {
            if (!e.getStatusCode().is5xxServerError()) {
                throw e;
            }
            enqueueFallback(update, e);
        }
    }

    private void enqueueFallback(LinkUpdate update, RuntimeException e) {
        var outboxId = outboxService.enqueue(update);
        log.atWarn()
                .setCause(e)
                .setMessage("HTTP notification failed, queued Kafka fallback")
                .addKeyValue("link_id", update.id())
                .addKeyValue("outbox_id", outboxId)
                .log();
    }
}
