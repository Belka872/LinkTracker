package backend.academy.linktracker.bot;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import backend.academy.linktracker.notification.LinkUpdateEvent;
import com.pengrad.telegrambot.TelegramBot;
import com.pengrad.telegrambot.UpdatesListener;
import com.pengrad.telegrambot.request.BaseRequest;
import com.pengrad.telegrambot.request.SendMessage;
import com.pengrad.telegrambot.response.BaseResponse;
import com.pengrad.telegrambot.response.SendResponse;
import com.pengrad.telegrambot.utility.BotUtils;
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
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.atomic.AtomicInteger;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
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
        properties = {
            "app.telegram.url=http://localhost:18080/bot",
            "app.telegram.token=test-token",
            "app.scrapper.base-url=http://localhost:18081",
            "app.kafka.link-updates.enabled=true",
            "app.kafka.link-updates.topic=link-updates-bot-test",
            "app.kafka.link-updates.dlt-topic=link-updates-bot-test-dlt",
            "app.kafka.link-updates.partitions=1",
            "app.kafka.link-updates.replicas=1",
            "app.kafka.link-updates.consumer-group=bot-link-updates-test-consumer",
            "app.kafka.link-updates.concurrency=1",
            "app.kafka.link-updates.retry-attempts=2",
            "app.kafka.link-updates.retry-delay-ms=100",
            "spring.cloud.discovery.enabled=false",
            "spring.cloud.service-registry.auto-registration.enabled=false"
        })
class KafkaLinkUpdateConsumerTest {
    private static final String TOPIC = "link-updates-bot-test";
    private static final String DLT_TOPIC = "link-updates-bot-test-dlt";

    @Container
    static final KafkaContainer KAFKA = new KafkaContainer(DockerImageName.parse("apache/kafka-native:4.1.1"));

    @Autowired
    private RecordingTelegramBot telegramBot;

    @DynamicPropertySource
    static void kafkaProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.kafka.bootstrap-servers", KAFKA::getBootstrapServers);
        registry.add("spring.kafka.properties.schema.registry.url", () -> "mock://bot-test");
    }

    @BeforeEach
    void resetTelegramBot() {
        telegramBot.reset();
    }

    @Test
    void shouldProcessValidKafkaMessage() {
        sendAvro(1L, validEvent(1L, "valid kafka update"));

        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> assertThat(telegramBot.messages())
                .extracting(SendMessage::getText)
                .contains("valid kafka update"));
    }

    @Test
    void shouldSendInvalidDataToDltWithoutProcessing() {
        sendAvro(
                2L,
                LinkUpdateEvent.newBuilder()
                        .setId(0L)
                        .setUrl("https://github.com/octocat/Hello-World")
                        .setDescription("")
                        .setTgChatIds(List.of())
                        .build());

        ConsumerRecord<Long, LinkUpdateEvent> dltRecord = waitForAvroDltRecordByKey(2L);

        assertThat(dltRecord.value().getId()).isZero();
        assertThat(telegramBot.messages()).isEmpty();
    }

    @Test
    void shouldSendMalformedJsonToDltWithoutProcessing() {
        sendMalformedBytes(3L, "{ \"id\":".getBytes());

        ConsumerRecord<Long, byte[]> dltRecord = waitForBytesDltRecordByKey(3L);

        assertThat(new String(dltRecord.value())).contains("{ \"id\":");
        assertThat(telegramBot.messages()).isEmpty();
    }

    @Test
    void shouldRetryProcessingFailureAndSendToDlt() {
        telegramBot.failAlways();

        sendAvro(4L, validEvent(4L, "always failing update"));

        ConsumerRecord<Long, LinkUpdateEvent> dltRecord = waitForAvroDltRecordByKey(4L);
        assertThat(dltRecord.value().getDescription()).isEqualTo("always failing update");
        assertThat(telegramBot.sendAttempts()).isGreaterThanOrEqualTo(2);
        assertThat(telegramBot.messages()).isEmpty();
    }

    @Test
    void shouldRetryTemporaryFailureAndProcessSuccessfully() {
        telegramBot.failNext(1);

        sendAvro(5L, validEvent(5L, "temporary failure update"));

        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> {
            assertThat(telegramBot.messages()).extracting(SendMessage::getText).contains("temporary failure update");
            assertThat(telegramBot.sendAttempts()).isGreaterThanOrEqualTo(2);
        });
        assertThat(readAvroDltRecordByKey(5L, Duration.ofSeconds(1))).isEmpty();
    }

    private void sendAvro(long key, LinkUpdateEvent event) {
        try (KafkaProducer<Long, LinkUpdateEvent> producer = new KafkaProducer<>(avroProducerProperties())) {
            producer.send(new ProducerRecord<>(TOPIC, key, event)).get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while sending test message", e);
        } catch (ExecutionException e) {
            throw new IllegalStateException("Failed to send test message", e.getCause());
        }
    }

    private void sendMalformedBytes(long key, byte[] value) {
        try (KafkaProducer<Long, byte[]> producer = new KafkaProducer<>(bytesProducerProperties())) {
            producer.send(new ProducerRecord<>(TOPIC, key, value)).get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while sending malformed test message", e);
        } catch (ExecutionException e) {
            throw new IllegalStateException("Failed to send malformed test message", e.getCause());
        }
    }

    private ConsumerRecord<Long, LinkUpdateEvent> waitForAvroDltRecordByKey(long key) {
        return readAvroDltRecordByKey(key, Duration.ofSeconds(10)).orElseThrow();
    }

    private ConsumerRecord<Long, byte[]> waitForBytesDltRecordByKey(long key) {
        return readBytesDltRecordByKey(key, Duration.ofSeconds(10)).orElseThrow();
    }

    private Optional<ConsumerRecord<Long, LinkUpdateEvent>> readAvroDltRecordByKey(long key, Duration timeout) {
        try (KafkaConsumer<Long, byte[]> consumer = new KafkaConsumer<>(bytesConsumerProperties())) {
            consumer.subscribe(List.of(DLT_TOPIC));
            AtomicReference<ConsumerRecord<Long, LinkUpdateEvent>> result = new AtomicReference<>();
            KafkaAvroDeserializer deserializer = new KafkaAvroDeserializer();
            deserializer.configure(
                    Map.of(
                            AbstractKafkaSchemaSerDeConfig.SCHEMA_REGISTRY_URL_CONFIG,
                            "mock://bot-test",
                            KafkaAvroDeserializerConfig.SPECIFIC_AVRO_READER_CONFIG,
                            true),
                    false);
            long deadline = System.nanoTime() + timeout.toNanos();
            while (System.nanoTime() < deadline && result.get() == null) {
                consumer.poll(Duration.ofMillis(250)).forEach(record -> {
                    if (record.key() != null && record.key() == key) {
                        LinkUpdateEvent value =
                                (LinkUpdateEvent) deserializer.deserialize(record.topic(), record.value());
                        result.compareAndSet(
                                null,
                                new ConsumerRecord<>(
                                        record.topic(), record.partition(), record.offset(), record.key(), value));
                    }
                });
            }
            return Optional.ofNullable(result.get());
        }
    }

    private Optional<ConsumerRecord<Long, byte[]>> readBytesDltRecordByKey(long key, Duration timeout) {
        try (KafkaConsumer<Long, byte[]> consumer = new KafkaConsumer<>(bytesConsumerProperties())) {
            return readDltRecordByKey(consumer, key, timeout);
        }
    }

    private <T> Optional<ConsumerRecord<Long, T>> readDltRecordByKey(
            KafkaConsumer<Long, T> consumer, long key, Duration timeout) {
        consumer.subscribe(List.of(DLT_TOPIC));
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
        props.put(AbstractKafkaSchemaSerDeConfig.SCHEMA_REGISTRY_URL_CONFIG, "mock://bot-test");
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

    private Properties avroConsumerProperties() {
        Properties props = commonConsumerProperties();
        props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, KafkaAvroDeserializer.class.getName());
        props.put(AbstractKafkaSchemaSerDeConfig.SCHEMA_REGISTRY_URL_CONFIG, "mock://bot-test");
        props.put(KafkaAvroDeserializerConfig.SPECIFIC_AVRO_READER_CONFIG, true);
        return props;
    }

    private Properties bytesConsumerProperties() {
        Properties props = commonConsumerProperties();
        props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, ByteArrayDeserializer.class.getName());
        return props;
    }

    private Properties commonConsumerProperties() {
        Properties props = new Properties();
        props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, KAFKA.getBootstrapServers());
        props.put(ConsumerConfig.GROUP_ID_CONFIG, "bot-dlt-test-" + UUID.randomUUID());
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, LongDeserializer.class.getName());
        return props;
    }

    private LinkUpdateEvent validEvent(long id, String description) {
        return LinkUpdateEvent.newBuilder()
                .setId(id)
                .setUrl("https://github.com/octocat/Hello-World")
                .setDescription(description)
                .setTgChatIds(List.of(777L))
                .build();
    }

    @TestConfiguration
    static class TelegramStubConfiguration {

        @Bean
        @Primary
        RecordingTelegramBot recordingTelegramBot() {
            return new RecordingTelegramBot();
        }
    }

    static final class RecordingTelegramBot extends TelegramBot {
        private final List<SendMessage> messages = new CopyOnWriteArrayList<>();
        private final AtomicInteger sendAttempts = new AtomicInteger();
        private final AtomicInteger failuresRemaining = new AtomicInteger();
        private volatile boolean alwaysFail;

        private RecordingTelegramBot() {
            super("test-token");
        }

        @Override
        public <T extends BaseRequest<T, R>, R extends BaseResponse> R execute(BaseRequest<T, R> request) {
            if (request instanceof SendMessage sendMessage) {
                sendAttempts.incrementAndGet();
                if (alwaysFail || failuresRemaining.getAndUpdate(value -> Math.max(0, value - 1)) > 0) {
                    throw new IllegalStateException("Telegram is unavailable");
                }
                messages.add(sendMessage);
                SendResponse response =
                        BotUtils.fromJson("{\"ok\":true,\"result\":{\"message_id\":1}}", SendResponse.class);
                return (R) response;
            }
            return null;
        }

        @Override
        public void setUpdatesListener(UpdatesListener listener) {}

        List<SendMessage> messages() {
            return List.copyOf(messages);
        }

        int sendAttempts() {
            return sendAttempts.get();
        }

        void failAlways() {
            alwaysFail = true;
        }

        void failNext(int count) {
            failuresRemaining.set(count);
        }

        void reset() {
            messages.clear();
            sendAttempts.set(0);
            failuresRemaining.set(0);
            alwaysFail = false;
        }
    }
}
