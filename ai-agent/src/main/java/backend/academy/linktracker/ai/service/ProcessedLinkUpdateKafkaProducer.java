package backend.academy.linktracker.ai.service;

import backend.academy.linktracker.ai.configuration.KafkaProducerConfiguration;
import backend.academy.linktracker.ai.configuration.ProcessedUpdatesKafkaProperties;
import backend.academy.linktracker.ai.dto.ProcessedLinkUpdate;
import backend.academy.linktracker.notification.LinkUpdateEvent;
import java.util.concurrent.ExecutionException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

@Service
@Slf4j
@ConditionalOnProperty(prefix = "app.kafka.raw-updates", name = "enabled", havingValue = "true", matchIfMissing = true)
public class ProcessedLinkUpdateKafkaProducer {

    private final KafkaTemplate<Long, LinkUpdateEvent> kafkaTemplate;
    private final ProcessedUpdatesKafkaProperties properties;

    public ProcessedLinkUpdateKafkaProducer(
            @Qualifier(KafkaProducerConfiguration.PROCESSED_UPDATES_KAFKA_TEMPLATE)
                    KafkaTemplate<Long, LinkUpdateEvent> kafkaTemplate,
            ProcessedUpdatesKafkaProperties properties) {
        this.kafkaTemplate = kafkaTemplate;
        this.properties = properties;
    }

    public void send(ProcessedLinkUpdate update) {
        try {
            log.atInfo()
                    .setMessage("Sending processed link update to Kafka")
                    .addKeyValue("topic", properties.getTopic())
                    .addKeyValue("key", update.id())
                    .log();
            var result = kafkaTemplate
                    .send(properties.getTopic(), update.id(), toAvroEvent(update))
                    .get();
            var metadata = result.getRecordMetadata();
            log.atInfo()
                    .setMessage("Sent processed link update to Kafka")
                    .addKeyValue("topic", metadata.topic())
                    .addKeyValue("partition", metadata.partition())
                    .addKeyValue("offset", metadata.offset())
                    .addKeyValue("key", update.id())
                    .log();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while sending processed link update to Kafka", e);
        } catch (ExecutionException e) {
            throw new IllegalStateException("Failed to send processed link update to Kafka", e.getCause());
        }
    }

    private static LinkUpdateEvent toAvroEvent(ProcessedLinkUpdate update) {
        return LinkUpdateEvent.newBuilder()
                .setId(update.id())
                .setUrl(update.url())
                .setDescription(update.description())
                .setAuthor(null)
                .setTgChatIds(update.tgChatIds())
                .setPriority(update.priority().name())
                .build();
    }
}
