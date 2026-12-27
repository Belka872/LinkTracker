package backend.academy.linktracker.scrapper.service;

import backend.academy.linktracker.notification.LinkUpdateEvent;
import backend.academy.linktracker.scrapper.configuration.KafkaNotificationsEnabledCondition;
import backend.academy.linktracker.scrapper.configuration.KafkaProducerConfiguration;
import backend.academy.linktracker.scrapper.dto.LinkUpdate;
import backend.academy.linktracker.scrapper.metrics.ScrapperMetrics;
import backend.academy.linktracker.scrapper.properties.LinkUpdatesKafkaProperties;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.concurrent.ExecutionException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Conditional;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

@Service
@Conditional(KafkaNotificationsEnabledCondition.class)
@Slf4j
public class KafkaNotificationSender {

    private final KafkaTemplate<Long, LinkUpdateEvent> kafkaTemplate;
    private final LinkUpdatesKafkaProperties properties;
    private final ScrapperMetrics metrics;

    public KafkaNotificationSender(
            @Qualifier(KafkaProducerConfiguration.LINK_UPDATES_KAFKA_TEMPLATE)
                    KafkaTemplate<Long, LinkUpdateEvent> kafkaTemplate,
            LinkUpdatesKafkaProperties properties,
            ScrapperMetrics metrics) {
        this.kafkaTemplate = kafkaTemplate;
        this.properties = properties;
        this.metrics = metrics;
    }

    public void sendLinkUpdate(@NotNull LinkUpdate update) {
        sendLinkUpdate(properties.getTopic(), update.id(), update);
    }

    public void sendLinkUpdate(@NotBlank String topic, @Positive long key, @NotNull LinkUpdate update) {
        metrics.timeRequest("kafka", topic, () -> {
            try {
                var result = kafkaTemplate.send(topic, key, toAvroEvent(update)).get();
                var metadata = result.getRecordMetadata();
                log.atInfo()
                        .setMessage("Sent link update to Kafka")
                        .addKeyValue("topic", metadata.topic())
                        .addKeyValue("partition", metadata.partition())
                        .addKeyValue("offset", metadata.offset())
                        .addKeyValue("key", key)
                        .log();
                return null;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Interrupted while sending link update to Kafka", e);
            } catch (ExecutionException e) {
                throw new IllegalStateException("Failed to send link update to Kafka", e.getCause());
            }
        });
    }

    private static LinkUpdateEvent toAvroEvent(LinkUpdate update) {
        return LinkUpdateEvent.newBuilder()
                .setId(update.id())
                .setUrl(update.url().toString())
                .setDescription(update.description())
                .setAuthor(update.author())
                .setTgChatIds(update.tgChatIds())
                .build();
    }
}
