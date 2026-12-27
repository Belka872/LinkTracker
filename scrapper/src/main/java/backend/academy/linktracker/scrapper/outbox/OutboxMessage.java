package backend.academy.linktracker.scrapper.outbox;

import java.time.Instant;
import java.util.UUID;
import lombok.Builder;

@Builder
public record OutboxMessage(
        UUID id,
        long aggregateId,
        String topic,
        String messageKey,
        String payload,
        OutboxMessageStatus status,
        int attempts,
        Instant createdAt,
        Instant nextAttemptAt,
        Instant sentAt,
        String lastError) {}
