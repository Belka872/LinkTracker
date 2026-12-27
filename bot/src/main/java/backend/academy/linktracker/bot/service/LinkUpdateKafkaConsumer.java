package backend.academy.linktracker.bot.service;

import backend.academy.linktracker.bot.configuration.KafkaConsumerConfiguration;
import backend.academy.linktracker.bot.dto.LinkUpdate;
import backend.academy.linktracker.notification.LinkUpdateEvent;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validator;
import java.net.URI;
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
@ConditionalOnProperty(prefix = "app.kafka.link-updates", name = "enabled", havingValue = "true", matchIfMissing = true)
public class LinkUpdateKafkaConsumer {
    private final BotNotificationService notificationService;
    private final Validator validator;

    @KafkaListener(
            topics = "${app.kafka.link-updates.topic}",
            groupId = "${app.kafka.link-updates.consumer-group}",
            containerFactory = KafkaConsumerConfiguration.LINK_UPDATES_KAFKA_LISTENER_CONTAINER_FACTORY)
    public void consume(ConsumerRecord<Long, LinkUpdateEvent> record, Acknowledgment acknowledgment) {
        log.atInfo()
                .setMessage("Received link update from Kafka")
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

        notificationService.sendLinkUpdate(update);
        acknowledgment.acknowledge();
    }

    private static LinkUpdate toDto(LinkUpdateEvent event) {
        return new LinkUpdate(event.getId(), URI.create(event.getUrl()), event.getDescription(), event.getTgChatIds());
    }
}
