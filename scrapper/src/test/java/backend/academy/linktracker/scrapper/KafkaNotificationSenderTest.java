package backend.academy.linktracker.scrapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import backend.academy.linktracker.notification.LinkUpdateEvent;
import backend.academy.linktracker.scrapper.configuration.KafkaProducerConfiguration;
import backend.academy.linktracker.scrapper.configuration.KafkaTopicConfiguration;
import backend.academy.linktracker.scrapper.dto.LinkUpdate;
import backend.academy.linktracker.scrapper.metrics.ScrapperMetrics;
import backend.academy.linktracker.scrapper.properties.LinkUpdatesKafkaProperties;
import backend.academy.linktracker.scrapper.service.KafkaNotificationSender;
import io.confluent.kafka.serializers.AbstractKafkaSchemaSerDeConfig;
import io.confluent.kafka.serializers.KafkaAvroDeserializer;
import io.confluent.kafka.serializers.KafkaAvroDeserializerConfig;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.Properties;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.LongDeserializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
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
            KafkaTopicConfiguration.class,
            KafkaNotificationSender.class,
            ScrapperMetrics.class,
            KafkaNotificationSenderTest.MetricsTestConfiguration.class
        },
        properties = {
            "app.notifications.strategy=kafka",
            "app.kafka.link-updates.topic=link-updates-producer-test",
            "app.kafka.link-updates.dlt-topic=link-updates-producer-test-dlt",
            "app.kafka.link-updates.partitions=1",
            "app.kafka.link-updates.replicas=1"
        })
@EnableConfigurationProperties(LinkUpdatesKafkaProperties.class)
class KafkaNotificationSenderTest {

    @Container
    static final KafkaContainer KAFKA = new KafkaContainer(DockerImageName.parse("apache/kafka-native:4.1.1"));

    @Autowired
    private KafkaNotificationSender sender;

    @Autowired
    private LinkUpdatesKafkaProperties properties;

    @DynamicPropertySource
    static void kafkaProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.kafka.bootstrap-servers", KAFKA::getBootstrapServers);
        registry.add("spring.kafka.properties.schema.registry.url", () -> "mock://producer-test");
    }

    @Test
    void shouldSendLinkUpdateAsAvroToKafka() {
        LinkUpdate update = new LinkUpdate(
                42L,
                URI.create("https://github.com/octocat/Hello-World"),
                "Repository was updated",
                "octocat",
                List.of(100L, 200L));

        sender.sendLinkUpdate(update);

        ConsumerRecord<Long, LinkUpdateEvent> record = readSingleRecord(properties.getTopic());
        assertThat(record.key()).isEqualTo(update.id());
        assertThat(record.value().getId()).isEqualTo(update.id());
        assertThat(record.value().getUrl()).isEqualTo("https://github.com/octocat/Hello-World");
        assertThat(record.value().getDescription()).isEqualTo("Repository was updated");
        assertThat(record.value().getAuthor()).isEqualTo("octocat");
        assertThat(record.value().getTgChatIds()).containsExactly(100L, 200L);
    }

    private ConsumerRecord<Long, LinkUpdateEvent> readSingleRecord(String topic) {
        try (KafkaConsumer<Long, LinkUpdateEvent> consumer = new KafkaConsumer<>(consumerProperties())) {
            consumer.subscribe(List.of(topic));
            AtomicReference<ConsumerRecord<Long, LinkUpdateEvent>> record = new AtomicReference<>();
            await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> {
                consumer.poll(Duration.ofMillis(250)).forEach(item -> record.compareAndSet(null, item));
                assertThat(record.get()).isNotNull();
            });
            return record.get();
        }
    }

    private Properties consumerProperties() {
        Properties props = new Properties();
        props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, KAFKA.getBootstrapServers());
        props.put(ConsumerConfig.GROUP_ID_CONFIG, "producer-test-" + UUID.randomUUID());
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, LongDeserializer.class.getName());
        props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, KafkaAvroDeserializer.class.getName());
        props.put(AbstractKafkaSchemaSerDeConfig.SCHEMA_REGISTRY_URL_CONFIG, "mock://producer-test");
        props.put(KafkaAvroDeserializerConfig.SPECIFIC_AVRO_READER_CONFIG, true);
        return props;
    }

    @TestConfiguration
    static class MetricsTestConfiguration {

        @Bean
        MeterRegistry meterRegistry() {
            return new SimpleMeterRegistry();
        }
    }
}
