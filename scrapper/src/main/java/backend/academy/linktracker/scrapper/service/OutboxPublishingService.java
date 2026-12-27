package backend.academy.linktracker.scrapper.service;

import backend.academy.linktracker.scrapper.configuration.KafkaNotificationsEnabledCondition;
import backend.academy.linktracker.scrapper.outbox.OutboxMessage;
import backend.academy.linktracker.scrapper.outbox.OutboxMessageStatus;
import backend.academy.linktracker.scrapper.properties.OutboxProperties;
import backend.academy.linktracker.scrapper.repository.table.OutboxRepository;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Conditional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Conditional(KafkaNotificationsEnabledCondition.class)
@RequiredArgsConstructor
@Slf4j
public class OutboxPublishingService {
    private static final int MAX_ERROR_LENGTH = 2000;

    private final OutboxRepository outboxRepository;
    private final OutboxService outboxService;
    private final KafkaNotificationSender kafkaNotificationSender;
    private final OutboxProperties outboxProperties;

    @Transactional
    public int publishPending() {
        var messages = outboxRepository.findReadyForPublishing(outboxProperties.getBatchSize());
        for (OutboxMessage message : messages) {
            publish(message);
        }
        return messages.size();
    }

    private void publish(OutboxMessage message) {
        try {
            kafkaNotificationSender.sendLinkUpdate(
                    message.topic(), Long.parseLong(message.messageKey()), outboxService.deserialize(message));
            outboxRepository.markSent(message.id(), Instant.now());
            log.atInfo()
                    .setMessage("Published outbox message to Kafka")
                    .addKeyValue("outbox_id", message.id())
                    .addKeyValue("topic", message.topic())
                    .addKeyValue("key", message.messageKey())
                    .log();
        } catch (Exception e) {
            int attempts = message.attempts() + 1;
            String lastError = truncateError(e);
            OutboxMessageStatus status = attempts >= outboxProperties.getMaxAttempts()
                    ? OutboxMessageStatus.FAILED
                    : OutboxMessageStatus.NEW;
            Instant nextAttemptAt = null;
            if (status == OutboxMessageStatus.FAILED) {
                outboxRepository.markFailedPermanently(message.id(), attempts, lastError);
            } else {
                nextAttemptAt = Instant.now().plusMillis(outboxProperties.getRetryDelayMs());
                outboxRepository.markFailedAttempt(message.id(), attempts, nextAttemptAt, lastError);
            }
            log.atWarn()
                    .setCause(e)
                    .setMessage("Failed to publish outbox message to Kafka")
                    .addKeyValue("outbox_id", message.id())
                    .addKeyValue("status", status)
                    .addKeyValue("attempts", attempts)
                    .addKeyValue("next_attempt_at", nextAttemptAt)
                    .log();
        }
    }

    private static String truncateError(Exception e) {
        String message = e.getMessage();
        if (message == null || message.isBlank()) {
            message = e.getClass().getName();
        }
        if (message.length() <= MAX_ERROR_LENGTH) {
            return message;
        }
        return message.substring(0, MAX_ERROR_LENGTH);
    }
}
