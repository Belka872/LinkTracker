package backend.academy.linktracker.scrapper.service;

import backend.academy.linktracker.scrapper.dto.LinkUpdate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
@ConditionalOnProperty(prefix = "app.notifications", name = "strategy", havingValue = "kafka", matchIfMissing = true)
public class OutboxNotificationSender implements NotificationSender {
    private final OutboxService outboxService;

    @Override
    public void sendLinkUpdate(LinkUpdate update) {
        var outboxId = outboxService.enqueue(update);
        log.atInfo()
                .setMessage("Queued link update in transactional outbox")
                .addKeyValue("outbox_id", outboxId)
                .addKeyValue("link_id", update.id())
                .log();
    }
}
