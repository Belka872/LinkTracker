package backend.academy.linktracker.bot.configuration;

import backend.academy.linktracker.bot.properties.LinkUpdatesKafkaProperties;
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
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.errors.RetriableException;
import org.apache.kafka.common.serialization.LongDeserializer;
import org.apache.kafka.common.serialization.LongSerializer;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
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
@ConditionalOnProperty(prefix = "app.kafka.link-updates", name = "enabled", havingValue = "true", matchIfMissing = true)
public class KafkaConsumerConfiguration {
    public static final String LINK_UPDATES_KAFKA_LISTENER_CONTAINER_FACTORY =
            "linkUpdatesKafkaListenerContainerFactory";
    public static final String LINK_UPDATES_DLT_KAFKA_TEMPLATE = "linkUpdatesDltKafkaTemplate";

    @Bean(LINK_UPDATES_KAFKA_LISTENER_CONTAINER_FACTORY)
    ConcurrentKafkaListenerContainerFactory<Long, LinkUpdateEvent> linkUpdatesKafkaListenerContainerFactory(
            @Value("${spring.kafka.bootstrap-servers}") String bootstrapServers,
            @Value("${spring.kafka.properties.schema.registry.url}") String schemaRegistryUrl,
            @Value("${spring.kafka.consumer.auto-offset-reset:earliest}") String autoOffsetReset,
            @Value("${spring.kafka.consumer.enable-auto-commit:false}") boolean enableAutoCommit,
            LinkUpdatesKafkaProperties properties,
            DefaultErrorHandler linkUpdatesErrorHandler) {
        Map<String, Object> consumerProperties = new HashMap<>();
        consumerProperties.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        consumerProperties.put(ConsumerConfig.GROUP_ID_CONFIG, properties.getConsumerGroup());
        consumerProperties.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, ErrorHandlingDeserializer.class);
        consumerProperties.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, ErrorHandlingDeserializer.class);
        consumerProperties.put(ErrorHandlingDeserializer.KEY_DESERIALIZER_CLASS, LongDeserializer.class);
        consumerProperties.put(ErrorHandlingDeserializer.VALUE_DESERIALIZER_CLASS, KafkaAvroDeserializer.class);
        consumerProperties.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, autoOffsetReset);
        consumerProperties.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, enableAutoCommit);
        consumerProperties.put(AbstractKafkaSchemaSerDeConfig.SCHEMA_REGISTRY_URL_CONFIG, schemaRegistryUrl);
        consumerProperties.put(KafkaAvroDeserializerConfig.SPECIFIC_AVRO_READER_CONFIG, true);
        consumerProperties.put(KafkaAvroDeserializerConfig.SPECIFIC_AVRO_VALUE_TYPE_CONFIG, LinkUpdateEvent.class);

        var factory = new ConcurrentKafkaListenerContainerFactory<Long, LinkUpdateEvent>();
        factory.setConsumerFactory(new DefaultKafkaConsumerFactory<>(consumerProperties));
        factory.setConcurrency(properties.getConcurrency());
        factory.setCommonErrorHandler(linkUpdatesErrorHandler);
        factory.getContainerProperties().setAckMode(ContainerProperties.AckMode.MANUAL_IMMEDIATE);
        return factory;
    }

    @Bean
    DefaultErrorHandler linkUpdatesErrorHandler(
            DeadLetterPublishingRecoverer recoverer, LinkUpdatesKafkaProperties properties) {
        long retries = Math.max(0, properties.getRetryAttempts() - 1L);
        DefaultErrorHandler errorHandler =
                new DefaultErrorHandler(recoverer, new FixedBackOff(properties.getRetryDelayMs(), retries));
        errorHandler.addNotRetryableExceptions(
                DeserializationException.class, ConstraintViolationException.class, IllegalArgumentException.class);
        errorHandler.addRetryableExceptions(
                IOException.class, UncheckedIOException.class, RetriableException.class, ResourceAccessException.class);
        errorHandler.setCommitRecovered(true);
        return errorHandler;
    }

    @Bean
    DeadLetterPublishingRecoverer linkUpdatesDeadLetterPublishingRecoverer(
            @Qualifier(LINK_UPDATES_DLT_KAFKA_TEMPLATE) KafkaTemplate<Long, LinkUpdateEvent> kafkaTemplate,
            LinkUpdatesKafkaProperties properties) {
        return new DeadLetterPublishingRecoverer(
                kafkaTemplate, (record, exception) -> new TopicPartition(properties.getDltTopic(), -1));
    }

    @Bean(LINK_UPDATES_DLT_KAFKA_TEMPLATE)
    KafkaTemplate<Long, LinkUpdateEvent> linkUpdatesDltKafkaTemplate(
            @Value("${spring.kafka.bootstrap-servers}") String bootstrapServers,
            @Value("${spring.kafka.properties.schema.registry.url}") String schemaRegistryUrl) {
        Map<String, Object> producerProperties = new HashMap<>();
        producerProperties.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        producerProperties.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, LongSerializer.class);
        producerProperties.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, KafkaAvroSerializer.class);
        producerProperties.put(AbstractKafkaSchemaSerDeConfig.SCHEMA_REGISTRY_URL_CONFIG, schemaRegistryUrl);

        return new KafkaTemplate<>(new DefaultKafkaProducerFactory<>(producerProperties));
    }
}
