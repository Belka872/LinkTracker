package backend.academy.linktracker.scrapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import backend.academy.linktracker.bot.configuration.KafkaConsumerConfiguration;
import backend.academy.linktracker.bot.configuration.KafkaTopicConfiguration;
import backend.academy.linktracker.bot.metrics.BotMetrics;
import backend.academy.linktracker.bot.service.BotNotificationService;
import backend.academy.linktracker.bot.service.LinkUpdateKafkaConsumer;
import backend.academy.linktracker.scrapper.configuration.KafkaProducerConfiguration;
import backend.academy.linktracker.scrapper.dto.LinkUpdate;
import backend.academy.linktracker.scrapper.metrics.ScrapperMetrics;
import backend.academy.linktracker.scrapper.service.KafkaNotificationSender;
import com.pengrad.telegrambot.TelegramBot;
import com.pengrad.telegrambot.request.BaseRequest;
import com.pengrad.telegrambot.request.SendMessage;
import com.pengrad.telegrambot.response.BaseResponse;
import com.pengrad.telegrambot.response.SendResponse;
import com.pengrad.telegrambot.utility.BotUtils;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.utility.DockerImageName;

@Testcontainers
@SpringBootTest(
        classes = {
            KafkaProducerConfiguration.class,
            KafkaNotificationSender.class,
            ScrapperMetrics.class,
            KafkaConsumerConfiguration.class,
            KafkaTopicConfiguration.class,
            BotMetrics.class,
            LinkUpdateKafkaConsumer.class,
            BotNotificationService.class,
            ScrapperKafkaBotIntegrationTest.KafkaPropertiesConfiguration.class,
            ScrapperKafkaBotIntegrationTest.TelegramStubConfiguration.class
        },
        properties = {
            "app.notifications.strategy=kafka",
            "app.kafka.link-updates.enabled=true",
            "app.kafka.link-updates.topic=link-updates-e2e-test",
            "app.kafka.link-updates.dlt-topic=link-updates-e2e-test-dlt",
            "app.kafka.link-updates.partitions=1",
            "app.kafka.link-updates.replicas=1",
            "app.kafka.link-updates.consumer-group=bot-link-updates-e2e-consumer",
            "app.kafka.link-updates.concurrency=1",
            "app.kafka.link-updates.retry-attempts=2",
            "app.kafka.link-updates.retry-delay-ms=100"
        })
class ScrapperKafkaBotIntegrationTest {

    @Container
    static final KafkaContainer KAFKA = new KafkaContainer(DockerImageName.parse("apache/kafka-native:4.1.1"));

    @Autowired
    private KafkaNotificationSender sender;

    @Autowired
    private RecordingTelegramBot telegramBot;

    @DynamicPropertySource
    static void kafkaProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.kafka.bootstrap-servers", KAFKA::getBootstrapServers);
        registry.add("spring.kafka.properties.schema.registry.url", () -> "mock://e2e-test");
    }

    @BeforeEach
    void resetTelegramBot() {
        telegramBot.reset();
    }

    @Test
    void shouldDeliverNotificationFromScrapperThroughKafkaToBot() {
        sender.sendLinkUpdate(new LinkUpdate(
                99L,
                URI.create("https://github.com/octocat/Hello-World"),
                "scrapper kafka integration update",
                "octocat",
                List.of(777L)));

        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> assertThat(telegramBot.messages())
                .extracting(SendMessage::getText)
                .contains("scrapper kafka integration update"));
    }

    @TestConfiguration
    @EnableConfigurationProperties({
        backend.academy.linktracker.scrapper.properties.LinkUpdatesKafkaProperties.class,
        backend.academy.linktracker.bot.properties.LinkUpdatesKafkaProperties.class
    })
    static class KafkaPropertiesConfiguration {}

    @TestConfiguration
    static class TelegramStubConfiguration {

        @Bean
        @Primary
        RecordingTelegramBot recordingTelegramBot() {
            return new RecordingTelegramBot();
        }

        @Bean
        Validator validator() {
            return Validation.buildDefaultValidatorFactory().getValidator();
        }

        @Bean
        MeterRegistry meterRegistry() {
            return new SimpleMeterRegistry();
        }
    }

    static final class RecordingTelegramBot extends TelegramBot {
        private final List<SendMessage> messages = new CopyOnWriteArrayList<>();

        private RecordingTelegramBot() {
            super("test-token");
        }

        @Override
        public <T extends BaseRequest<T, R>, R extends BaseResponse> R execute(BaseRequest<T, R> request) {
            if (request instanceof SendMessage sendMessage) {
                messages.add(sendMessage);
                SendResponse response =
                        BotUtils.fromJson("{\"ok\":true,\"result\":{\"message_id\":1}}", SendResponse.class);
                return (R) response;
            }
            return null;
        }

        List<SendMessage> messages() {
            return List.copyOf(messages);
        }

        void reset() {
            messages.clear();
        }
    }
}
