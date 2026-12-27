package backend.academy.linktracker.scrapper.service;

import backend.academy.linktracker.scrapper.configuration.KafkaNotificationsEnabledCondition;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Conditional;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@Conditional(KafkaNotificationsEnabledCondition.class)
@ConditionalOnProperty(prefix = "app.scheduler", name = "enabled", havingValue = "true", matchIfMissing = true)
@RequiredArgsConstructor
@Slf4j
public class OutboxPublisherJob {
    private final OutboxPublishingService outboxPublishingService;

    @Scheduled(fixedDelayString = "${app.outbox.publish-delay-ms:1000}")
    public void run() {
        int published = outboxPublishingService.publishPending();
        if (published > 0) {
            log.debug("Processed {} outbox message(s)", published);
        }
    }
}
