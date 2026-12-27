package backend.academy.linktracker.ai.configuration;

import backend.academy.linktracker.notification.LinkUpdateEvent;
import io.confluent.kafka.serializers.AbstractKafkaSchemaSerDeConfig;
import io.confluent.kafka.serializers.KafkaAvroDeserializer;
import io.confluent.kafka.serializers.KafkaAvroDeserializerConfig;
import io.confluent.kafka.serializers.KafkaAvroSerializer;
import jakarta.validation.ConstraintViolationException;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.HashMap;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.errors.RetriableException;
import org.apache.kafka.common.serialization.LongDeserializer;
import org.apache.kafka.common.serialization.LongSerializer;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.kafka.autoconfigure.KafkaProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.ContainerProperties;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.serializer.DeserializationException;
import org.springframework.kafka.support.serializer.ErrorHandlingDeserializer;
import org.springframework.util.backoff.FixedBackOff;
import org.springframework.web.client.ResourceAccessException;

@Configuration
@EnableKafka
@Slf4j
@ConditionalOnProperty(prefix = "app.kafka.raw-updates", name = "enabled", havingValue = "true", matchIfMissing = true)
public class KafkaConsumerConfiguration {
    public static final String RAW_UPDATES_KAFKA_LISTENER_CONTAINER_FACTORY = "rawUpdatesKafkaListenerContainerFactory";
    public static final String RAW_UPDATES_DLT_KAFKA_TEMPLATE = "rawUpdatesDltKafkaTemplate";

    @Bean(RAW_UPDATES_KAFKA_LISTENER_CONTAINER_FACTORY)
    ConcurrentKafkaListenerContainerFactory<Long, LinkUpdateEvent> rawUpdatesKafkaListenerContainerFactory(
            KafkaProperties kafkaProperties,
            RawUpdatesKafkaProperties properties,
            DefaultErrorHandler rawUpdatesErrorHandler) {
        Map<String, Object> consumerProperties = new HashMap<>();
        consumerProperties.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, kafkaProperties.getBootstrapServers());
        consumerProperties.put(ConsumerConfig.GROUP_ID_CONFIG, properties.getConsumerGroup());
        consumerProperties.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, ErrorHandlingDeserializer.class);
        consumerProperties.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, ErrorHandlingDeserializer.class);
        consumerProperties.put(ErrorHandlingDeserializer.KEY_DESERIALIZER_CLASS, LongDeserializer.class);
        consumerProperties.put(ErrorHandlingDeserializer.VALUE_DESERIALIZER_CLASS, KafkaAvroDeserializer.class);
        consumerProperties.put(
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG,
                kafkaProperties.getConsumer().getAutoOffsetReset());
        consumerProperties.put(
                ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG,
                kafkaProperties.getConsumer().getEnableAutoCommit());
        consumerProperties.put(
                AbstractKafkaSchemaSerDeConfig.SCHEMA_REGISTRY_URL_CONFIG,
                kafkaProperties.getProperties().get("schema.registry.url"));
        consumerProperties.put(KafkaAvroDeserializerConfig.SPECIFIC_AVRO_READER_CONFIG, true);
        consumerProperties.put(KafkaAvroDeserializerConfig.SPECIFIC_AVRO_VALUE_TYPE_CONFIG, LinkUpdateEvent.class);

        var factory = new ConcurrentKafkaListenerContainerFactory<Long, LinkUpdateEvent>();
        factory.setConsumerFactory(new DefaultKafkaConsumerFactory<>(consumerProperties));
        factory.setConcurrency(properties.getConcurrency());
        factory.setCommonErrorHandler(rawUpdatesErrorHandler);
        factory.getContainerProperties().setAckMode(ContainerProperties.AckMode.MANUAL_IMMEDIATE);
        return factory;
    }

    @Bean
    DefaultErrorHandler rawUpdatesErrorHandler(
            DeadLetterPublishingRecoverer recoverer, RawUpdatesKafkaProperties properties) {
        long retries = Math.max(0, properties.getRetryAttempts() - 1L);
        DefaultErrorHandler errorHandler =
                new DefaultErrorHandler(recoverer, new FixedBackOff(properties.getRetryDelayMs(), retries));
        errorHandler.addNotRetryableExceptions(
                DeserializationException.class, ConstraintViolationException.class, IllegalArgumentException.class);
        errorHandler.addRetryableExceptions(
                IOException.class, UncheckedIOException.class, RetriableException.class, ResourceAccessException.class);
        errorHandler.setCommitRecovered(true);
        errorHandler.setRetryListeners((record, exception, deliveryAttempt) -> log.atWarn()
                .setCause(exception)
                .setMessage("Failed to process raw link update from Kafka")
                .addKeyValue("topic", record.topic())
                .addKeyValue("partition", record.partition())
                .addKeyValue("offset", record.offset())
                .addKeyValue("key", record.key())
                .addKeyValue("delivery_attempt", deliveryAttempt)
                .log());
        return errorHandler;
    }

    @Bean
    DeadLetterPublishingRecoverer rawUpdatesDeadLetterPublishingRecoverer(
            @Qualifier(RAW_UPDATES_DLT_KAFKA_TEMPLATE) KafkaTemplate<Long, LinkUpdateEvent> kafkaTemplate,
            RawUpdatesKafkaProperties properties) {
        return new DeadLetterPublishingRecoverer(
                kafkaTemplate, (record, exception) -> new TopicPartition(properties.getDltTopic(), -1));
    }

    @Bean(RAW_UPDATES_DLT_KAFKA_TEMPLATE)
    KafkaTemplate<Long, LinkUpdateEvent> rawUpdatesDltKafkaTemplate(KafkaProperties kafkaProperties) {
        Map<String, Object> producerProperties = new HashMap<>();
        producerProperties.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, kafkaProperties.getBootstrapServers());
        producerProperties.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, LongSerializer.class);
        producerProperties.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, KafkaAvroSerializer.class);
        producerProperties.put(
                AbstractKafkaSchemaSerDeConfig.SCHEMA_REGISTRY_URL_CONFIG,
                kafkaProperties.getProperties().get("schema.registry.url"));

        return new KafkaTemplate<>(new DefaultKafkaProducerFactory<>(producerProperties));
    }
}
