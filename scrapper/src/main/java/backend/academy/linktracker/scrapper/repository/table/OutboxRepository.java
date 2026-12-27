package backend.academy.linktracker.scrapper.repository.table;

import backend.academy.linktracker.scrapper.outbox.OutboxMessage;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OutboxRepository {

    void insert(OutboxMessage message);

    List<OutboxMessage> findReadyForPublishing(int limit);

    Optional<OutboxMessage> findById(UUID id);

    void markSent(UUID id, Instant sentAt);

    void markFailedAttempt(UUID id, int attempts, Instant nextAttemptAt, String lastError);

    void markFailedPermanently(UUID id, int attempts, String lastError);
}
