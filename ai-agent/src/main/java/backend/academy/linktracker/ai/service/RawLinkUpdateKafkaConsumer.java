package backend.academy.linktracker.ai.service;

import backend.academy.linktracker.ai.configuration.KafkaConsumerConfiguration;
import backend.academy.linktracker.ai.dto.LinkUpdate;
import backend.academy.linktracker.notification.LinkUpdateEvent;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validator;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
@ConditionalOnProperty(prefix = "app.kafka.raw-updates", name = "enabled", havingValue = "true", matchIfMissing = true)
public class RawLinkUpdateKafkaConsumer {

    private final LinkUpdateProcessingService processingService;
    private final LinkUpdateGroupingService groupingService;
    private final Validator validator;

    @KafkaListener(
            topics = "${app.kafka.raw-updates.topic}",
            groupId = "${app.kafka.raw-updates.consumer-group}",
            containerFactory = KafkaConsumerConfiguration.RAW_UPDATES_KAFKA_LISTENER_CONTAINER_FACTORY)
    public void consume(ConsumerRecord<Long, LinkUpdateEvent> record, Acknowledgment acknowledgment) {
        log.atInfo()
                .setMessage("Received raw link update from Kafka")
                .addKeyValue("topic", record.topic())
                .addKeyValue("partition", record.partition())
                .addKeyValue("offset", record.offset())
                .addKeyValue("key", record.key())
                .log();

        LinkUpdate update = toDto(record.value());
        var violations = validator.validate(update);
        if (!violations.isEmpty()) {
            throw new ConstraintViolationException(violations);
        }

        processingService.process(update).ifPresentOrElse(groupingService::group, () -> log.atInfo()
                .setMessage("Skipped raw link update after filtering")
                .addKeyValue("link_id", update.id())
                .addKeyValue("url", update.url())
                .addKeyValue("author", update.author())
                .log());
        acknowledgment.acknowledge();
    }

    private static LinkUpdate toDto(LinkUpdateEvent event) {
        if (event == null) {
            throw new IllegalArgumentException("Link update event must not be null");
        }
        List<Long> tgChatIds = event.getTgChatIds() == null ? List.of() : List.copyOf(event.getTgChatIds());
        return new LinkUpdate(event.getId(), event.getUrl(), event.getDescription(), event.getAuthor(), tgChatIds);
    }
}
