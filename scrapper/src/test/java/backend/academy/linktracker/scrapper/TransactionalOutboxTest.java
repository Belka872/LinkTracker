package backend.academy.linktracker.scrapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;

import backend.academy.linktracker.scrapper.dto.LinkUpdate;
import backend.academy.linktracker.scrapper.links.NewTrackedLink;
import backend.academy.linktracker.scrapper.outbox.OutboxMessage;
import backend.academy.linktracker.scrapper.outbox.OutboxMessageStatus;
import backend.academy.linktracker.scrapper.repository.table.LinksTableRepository;
import backend.academy.linktracker.scrapper.repository.table.OutboxRepository;
import backend.academy.linktracker.scrapper.service.ChatService;
import backend.academy.linktracker.scrapper.service.KafkaNotificationSender;
import backend.academy.linktracker.scrapper.service.LinkService;
import backend.academy.linktracker.scrapper.service.LinkUpdateCommitService;
import backend.academy.linktracker.scrapper.service.OutboxPublishingService;
import backend.academy.linktracker.scrapper.service.OutboxService;
import java.net.URI;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.apache.kafka.clients.admin.AdminClientConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaAdmin;

@SpringBootTest(
        classes = {
            ScrapperApplication.class,
            TestcontainersConfiguration.class,
            TransactionalOutboxTest.KafkaSenderMockConfiguration.class
        },
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {
            "spring.task.scheduling.enabled=false",
            "app.scheduler.enabled=false",
            "spring.main.allow-bean-definition-overriding=true",
            "spring.kafka.bootstrap-servers=localhost:1",
            "app.persistence.access-type=SQL",
            "app.notifications.strategy=kafka",
            "app.kafka.link-updates.topic=link-updates-outbox-test",
            "app.kafka.link-updates.dlt-topic=link-updates-outbox-test-dlt",
            "app.kafka.link-updates.partitions=1",
            "app.kafka.link-updates.replicas=1",
            "app.outbox.retry-delay-ms=0",
            "app.outbox.max-attempts=2"
        })
class TransactionalOutboxTest {
    private static final long CHAT_ID = 123L;
    private static final URI URL = URI.create("https://github.com/octocat/outbox-test");
    private static final Instant LAST_UPDATED_AT = Instant.parse("2024-01-01T00:00:00Z");
    private static final Instant NEW_LAST_UPDATED_AT = Instant.parse("2024-01-02T00:00:00Z");

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ChatService chatService;

    @Autowired
    private LinkService linkService;

    @Autowired
    private LinksTableRepository linksTableRepository;

    @Autowired
    private LinkUpdateCommitService linkUpdateCommitService;

    @Autowired
    private OutboxService outboxService;

    @Autowired
    private OutboxPublishingService outboxPublishingService;

    @Autowired
    private OutboxRepository outboxRepository;

    @Autowired
    private KafkaNotificationSender kafkaNotificationSender;

    @BeforeEach
    void cleanDatabase() {
        TestDatabaseCleaner.truncate(
                jdbcTemplate,
                "outbox_messages, chat_tags, subscription_tags, subscription_filters, subscriptions, tags, links, chats");
        reset(kafkaNotificationSender);
    }

    @Test
    void shouldStoreOutboxMessageAndLinkStateInOneTransaction() {
        chatService.registerChat(CHAT_ID);
        var trackedLink =
                linkService.save(CHAT_ID, new NewTrackedLink(URL, List.of("work"), List.of(), LAST_UPDATED_AT));
        LinkUpdate update =
                new LinkUpdate(trackedLink.id(), URL, "Repository was updated", "octocat", List.of(CHAT_ID));

        linkUpdateCommitService.commitLinkUpdates(Map.of(CHAT_ID, trackedLink), NEW_LAST_UPDATED_AT, List.of(update));

        assertThat(linksTableRepository.findById(trackedLink.id()).orElseThrow().lastUpdatedAt())
                .isEqualTo(NEW_LAST_UPDATED_AT);
        List<OutboxMessage> messages = outboxRepository.findReadyForPublishing(10);
        assertThat(messages).hasSize(1);
        OutboxMessage message = messages.getFirst();
        assertThat(message.aggregateId()).isEqualTo(trackedLink.id());
        assertThat(message.topic()).isEqualTo("link-updates-outbox-test");
        assertThat(message.messageKey()).isEqualTo(String.valueOf(trackedLink.id()));
        assertThat(message.status()).isEqualTo(OutboxMessageStatus.NEW);
        assertThat(message.payload()).contains("Repository was updated");
    }

    @Test
    void shouldMarkOutboxMessageAsSentOnlyAfterSuccessfulKafkaPublish() {
        LinkUpdate update = new LinkUpdate(42L, URL, "Repository was updated", "octocat", List.of(CHAT_ID));
        var outboxId = outboxService.enqueue(update);

        outboxPublishingService.publishPending();

        OutboxMessage message = outboxRepository.findById(outboxId).orElseThrow();
        assertThat(message.status()).isEqualTo(OutboxMessageStatus.SENT);
        assertThat(message.sentAt()).isNotNull();
        verify(kafkaNotificationSender).sendLinkUpdate("link-updates-outbox-test", update.id(), update);
    }

    @Test
    void shouldMarkOutboxMessageFailedAfterMaxAttempts() {
        LinkUpdate update = new LinkUpdate(43L, URL, "Repository was updated", "octocat", List.of(CHAT_ID));
        var outboxId = outboxService.enqueue(update);
        doThrow(new IllegalStateException("Kafka is unavailable"))
                .when(kafkaNotificationSender)
                .sendLinkUpdate(anyString(), anyLong(), any(LinkUpdate.class));

        outboxPublishingService.publishPending();

        OutboxMessage failedMessage = outboxRepository.findById(outboxId).orElseThrow();
        assertThat(failedMessage.status()).isEqualTo(OutboxMessageStatus.NEW);
        assertThat(failedMessage.sentAt()).isNull();
        assertThat(failedMessage.attempts()).isEqualTo(1);
        assertThat(failedMessage.lastError()).contains("Kafka is unavailable");

        outboxPublishingService.publishPending();

        OutboxMessage permanentlyFailedMessage =
                outboxRepository.findById(outboxId).orElseThrow();
        assertThat(permanentlyFailedMessage.status()).isEqualTo(OutboxMessageStatus.FAILED);
        assertThat(permanentlyFailedMessage.sentAt()).isNull();
        assertThat(permanentlyFailedMessage.attempts()).isEqualTo(2);
        assertThat(permanentlyFailedMessage.lastError()).contains("Kafka is unavailable");
        assertThat(outboxRepository.findReadyForPublishing(10)).isEmpty();
    }

    @TestConfiguration
    static class KafkaSenderMockConfiguration {

        @Bean
        @Primary
        KafkaNotificationSender kafkaNotificationSender() {
            return mock(KafkaNotificationSender.class);
        }

        @Bean
        KafkaAdmin kafkaAdmin() {
            KafkaAdmin kafkaAdmin =
                    new KafkaAdmin(new HashMap<>(Map.of(AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG, "localhost:1")));
            kafkaAdmin.setAutoCreate(false);
            return kafkaAdmin;
        }
    }
}
