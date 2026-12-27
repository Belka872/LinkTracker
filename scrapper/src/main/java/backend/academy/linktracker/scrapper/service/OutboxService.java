package backend.academy.linktracker.scrapper.service;

import backend.academy.linktracker.scrapper.dto.LinkUpdate;
import backend.academy.linktracker.scrapper.outbox.OutboxMessage;
import backend.academy.linktracker.scrapper.outbox.OutboxMessageStatus;
import backend.academy.linktracker.scrapper.properties.LinkUpdatesKafkaProperties;
import backend.academy.linktracker.scrapper.repository.table.OutboxRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

@Service
@Validated
@RequiredArgsConstructor
public class OutboxService {
    private final OutboxRepository outboxRepository;
    private final LinkUpdatesKafkaProperties kafkaProperties;
    private final ObjectMapper objectMapper =
            JsonMapper.builder().findAndAddModules().build();

    @Transactional
    public UUID enqueue(@NotNull LinkUpdate update) {
        Instant now = Instant.now();
        UUID id = UUID.randomUUID();
        outboxRepository.insert(OutboxMessage.builder()
                .id(id)
                .aggregateId(update.id())
                .topic(kafkaProperties.getTopic())
                .messageKey(String.valueOf(update.id()))
                .payload(serialize(update))
                .status(OutboxMessageStatus.NEW)
                .attempts(0)
                .createdAt(now)
                .nextAttemptAt(now)
                .build());
        return id;
    }

    public LinkUpdate deserialize(@NotNull OutboxMessage message) {
        try {
            return objectMapper.readValue(message.payload(), LinkUpdate.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to deserialize outbox message " + message.id(), e);
        }
    }

    private String serialize(LinkUpdate update) {
        try {
            return objectMapper.writeValueAsString(update);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize link update for outbox", e);
        }
    }
}
