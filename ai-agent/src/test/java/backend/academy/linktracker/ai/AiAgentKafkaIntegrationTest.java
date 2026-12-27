package backend.academy.linktracker.ai;

import static org.assertj.core.api.Assertions.assertThat;

import backend.academy.linktracker.notification.LinkUpdateEvent;
import io.confluent.kafka.serializers.AbstractKafkaSchemaSerDeConfig;
import io.confluent.kafka.serializers.KafkaAvroDeserializer;
import io.confluent.kafka.serializers.KafkaAvroDeserializerConfig;
import io.confluent.kafka.serializers.KafkaAvroSerializer;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.atomic.AtomicReference;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.ByteArrayDeserializer;
import org.apache.kafka.common.serialization.ByteArraySerializer;
import org.apache.kafka.common.serialization.LongDeserializer;
import org.apache.kafka.common.serialization.LongSerializer;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.utility.DockerImageName;

@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(
        properties = {
            "app.kafka.raw-updates.enabled=true",
            "app.kafka.raw-updates.topic=link.raw-updates-ai-agent-test",
            "app.kafka.raw-updates.dlt-topic=link.raw-updates-ai-agent-test-dlt",
            "app.kafka.raw-updates.consumer-group=ai-agent-test-consumer",
            "app.kafka.raw-updates.concurrency=1",
            "app.kafka.raw-updates.retry-attempts=2",
            "app.kafka.raw-updates.retry-delay-ms=100",
            "app.kafka.processed-updates.topic=link.processed-updates-ai-agent-test",
            "app.kafka.processed-updates.partitions=1",
            "app.kafka.processed-updates.replicas=1",
            "app.ai-agent.filtering.stop-words=spam",
            "app.ai-agent.filtering.excluded-authors=bot-user",
            "app.ai-agent.filtering.min-length=1",
            "app.ai-agent.summarization.mode=stub",
            "app.ai-agent.summarization.threshold=20",
            "app.ai-agent.grouping.window-ms=200",
            "app.ai-agent.prioritization.high-keywords=critical,urgent",
            "app.ai-agent.prioritization.low-keywords=minor",
            "spring.cloud.discovery.enabled=false",
            "spring.cloud.service-registry.auto-registration.enabled=false"
        })
class AiAgentKafkaIntegrationTest {
    private static final String RAW_TOPIC = "link.raw-updates-ai-agent-test";
    private static final String PROCESSED_TOPIC = "link.processed-updates-ai-agent-test";
    private static final String RAW_DLT_TOPIC = "link.raw-updates-ai-agent-test-dlt";
    private static final String SCHEMA_REGISTRY_URL = "mock://ai-agent-test";

    @Container
    static final KafkaContainer KAFKA = new KafkaContainer(DockerImageName.parse("apache/kafka-native:4.1.1"));

    @DynamicPropertySource
    static void kafkaProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.kafka.bootstrap-servers", KAFKA::getBootstrapServers);
        registry.add("spring.kafka.properties.schema.registry.url", () -> SCHEMA_REGISTRY_URL);
    }

    @Test
    void shouldReceiveProcessAndPublishValidMessage() {
        sendAvro(
                1L,
                LinkUpdateEvent.newBuilder()
                        .setId(1L)
                        .setUrl("https://github.com/octocat/Hello-World")
                        .setDescription("This critical update is long enough to be summarized by stub")
                        .setAuthor("dev")
                        .setTgChatIds(List.of(777L))
                        .build());

        ConsumerRecord<Long, LinkUpdateEvent> record = waitForAvroRecord(PROCESSED_TOPIC, 1L);

        assertThat(record.value().getId()).isEqualTo(1L);
        assertThat(record.value().getUrl()).isEqualTo("https://github.com/octocat/Hello-World");
        assertThat(record.value().getDescription()).isEqualTo("This critical update...");
        assertThat(record.value().getTgChatIds()).containsExactly(777L);
        assertThat(record.value().getPriority()).isEqualTo("HIGH");
    }

    @Test
    void shouldGroupMultipleMessagesForSameChat() {
        sendAvro(
                3L,
                LinkUpdateEvent.newBuilder()
                        .setId(3L)
                        .setUrl("https://github.com/octocat/Hello-World")
                        .setDescription("First minor issue")
                        .setAuthor("dev")
                        .setTgChatIds(List.of(999L))
                        .build());

        sendAvro(
                4L,
                LinkUpdateEvent.newBuilder()
                        .setId(4L)
                        .setUrl("https://github.com/octocat/Hello-World")
                        .setDescription("Second critical bug")
                        .setAuthor("dev")
                        .setTgChatIds(List.of(999L))
                        .build());

        ConsumerRecord<Long, LinkUpdateEvent> record = waitForAvroRecord(PROCESSED_TOPIC, 3L);

        assertThat(record.value().getId()).isEqualTo(3L);
        assertThat(record.value().getDescription()).isEqualTo("1. First minor issue\n2. Second critical bug");
        assertThat(record.value().getTgChatIds()).containsExactly(999L);
        assertThat(record.value().getPriority()).isEqualTo("HIGH");
    }

    @Test
    void shouldNotPublishFilteredMessage() {
        sendAvro(
                5L,
                LinkUpdateEvent.newBuilder()
                        .setId(5L)
                        .setUrl("https://github.com/octocat/Hello-World")
                        .setDescription("This update contains spam")
                        .setAuthor("dev")
                        .setTgChatIds(List.of(777L))
                        .build());

        assertThat(readAvroRecord(PROCESSED_TOPIC, 5L, Duration.ofSeconds(2))).isEmpty();
    }

    @Test
    void shouldSendMalformedMessageToDltWithoutPublishingProcessedMessage() {
        sendMalformedBytes(2L, "{ \"id\":".getBytes());

        ConsumerRecord<Long, byte[]> dltRecord = waitForBytesRecord(RAW_DLT_TOPIC, 2L);

        assertThat(new String(dltRecord.value())).contains("{ \"id\":");
        assertThat(readAvroRecord(PROCESSED_TOPIC, 2L, Duration.ofSeconds(1))).isEmpty();
    }

    private void sendAvro(long key, LinkUpdateEvent event) {
        try (KafkaProducer<Long, LinkUpdateEvent> producer = new KafkaProducer<>(avroProducerProperties())) {
            producer.send(new ProducerRecord<>(RAW_TOPIC, key, event)).get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while sending test message", e);
        } catch (ExecutionException e) {
            throw new IllegalStateException("Failed to send test message", e.getCause());
        }
    }

    private void sendMalformedBytes(long key, byte[] value) {
        try (KafkaProducer<Long, byte[]> producer = new KafkaProducer<>(bytesProducerProperties())) {
            producer.send(new ProducerRecord<>(RAW_TOPIC, key, value)).get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while sending malformed test message", e);
        } catch (ExecutionException e) {
            throw new IllegalStateException("Failed to send malformed test message", e.getCause());
        }
    }

    private ConsumerRecord<Long, LinkUpdateEvent> waitForAvroRecord(String topic, long key) {
        return readAvroRecord(topic, key, Duration.ofSeconds(10)).orElseThrow();
    }

    private ConsumerRecord<Long, byte[]> waitForBytesRecord(String topic, long key) {
        return readBytesRecord(topic, key, Duration.ofSeconds(10)).orElseThrow();
    }

    private Optional<ConsumerRecord<Long, LinkUpdateEvent>> readAvroRecord(String topic, long key, Duration timeout) {
        try (KafkaConsumer<Long, byte[]> consumer = new KafkaConsumer<>(bytesConsumerProperties())) {
            Optional<ConsumerRecord<Long, byte[]>> record = readRecord(consumer, topic, key, timeout);
            if (record.isEmpty()) {
                return Optional.empty();
            }
            KafkaAvroDeserializer deserializer = new KafkaAvroDeserializer();
            deserializer.configure(
                    Map.of(
                            AbstractKafkaSchemaSerDeConfig.SCHEMA_REGISTRY_URL_CONFIG,
                            SCHEMA_REGISTRY_URL,
                            KafkaAvroDeserializerConfig.SPECIFIC_AVRO_READER_CONFIG,
                            true),
                    false);
            LinkUpdateEvent value = (LinkUpdateEvent)
                    deserializer.deserialize(record.get().topic(), record.get().value());
            return Optional.of(new ConsumerRecord<>(
                    record.get().topic(),
                    record.get().partition(),
                    record.get().offset(),
                    record.get().key(),
                    value));
        }
    }

    private Optional<ConsumerRecord<Long, byte[]>> readBytesRecord(String topic, long key, Duration timeout) {
        try (KafkaConsumer<Long, byte[]> consumer = new KafkaConsumer<>(bytesConsumerProperties())) {
            return readRecord(consumer, topic, key, timeout);
        }
    }

    private <T> Optional<ConsumerRecord<Long, T>> readRecord(
            KafkaConsumer<Long, T> consumer, String topic, long key, Duration timeout) {
        consumer.subscribe(List.of(topic));
        AtomicReference<ConsumerRecord<Long, T>> result = new AtomicReference<>();
        long deadline = System.nanoTime() + timeout.toNanos();
        while (System.nanoTime() < deadline && result.get() == null) {
            consumer.poll(Duration.ofMillis(250)).forEach(record -> {
                if (record.key() != null && record.key() == key) {
                    result.compareAndSet(null, record);
                }
            });
        }
        return Optional.ofNullable(result.get());
    }

    private Properties avroProducerProperties() {
        Properties props = commonProducerProperties();
        props.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, KafkaAvroSerializer.class.getName());
        props.put(AbstractKafkaSchemaSerDeConfig.SCHEMA_REGISTRY_URL_CONFIG, SCHEMA_REGISTRY_URL);
        return props;
    }

    private Properties bytesProducerProperties() {
        Properties props = commonProducerProperties();
        props.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, ByteArraySerializer.class.getName());
        return props;
    }

    private Properties commonProducerProperties() {
        Properties props = new Properties();
        props.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, KAFKA.getBootstrapServers());
        props.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, LongSerializer.class.getName());
        props.put(ProducerConfig.ACKS_CONFIG, "all");
        return props;
    }

    private Properties bytesConsumerProperties() {
        Properties props = new Properties();
        props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, KAFKA.getBootstrapServers());
        props.put(ConsumerConfig.GROUP_ID_CONFIG, "ai-agent-test-" + UUID.randomUUID());
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, LongDeserializer.class.getName());
        props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, ByteArrayDeserializer.class.getName());
        return props;
    }
}
