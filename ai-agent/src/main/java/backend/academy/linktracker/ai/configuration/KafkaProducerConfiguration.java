package backend.academy.linktracker.ai.configuration;

import backend.academy.linktracker.notification.LinkUpdateEvent;
import io.confluent.kafka.serializers.AbstractKafkaSchemaSerDeConfig;
import io.confluent.kafka.serializers.KafkaAvroSerializer;
import java.util.HashMap;
import java.util.Map;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.LongSerializer;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.kafka.autoconfigure.KafkaProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;

@Configuration
@ConditionalOnProperty(prefix = "app.kafka.raw-updates", name = "enabled", havingValue = "true", matchIfMissing = true)
public class KafkaProducerConfiguration {
    public static final String PROCESSED_UPDATES_KAFKA_TEMPLATE = "processedUpdatesKafkaTemplate";

    @Bean
    ProducerFactory<Long, LinkUpdateEvent> processedUpdatesProducerFactory(KafkaProperties kafkaProperties) {
        Map<String, Object> properties = new HashMap<>();
        properties.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, kafkaProperties.getBootstrapServers());
        properties.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, LongSerializer.class);
        properties.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, KafkaAvroSerializer.class);

        Map<String, String> producerProps = kafkaProperties.getProducer().getProperties();
        properties.put(ProducerConfig.ACKS_CONFIG, producerProps.getOrDefault("acks", "all"));
        properties.put(
                ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, producerProps.getOrDefault("enable.idempotence", "true"));
        properties.put(ProducerConfig.LINGER_MS_CONFIG, producerProps.getOrDefault("linger.ms", "100"));
        properties.put(
                ProducerConfig.DELIVERY_TIMEOUT_MS_CONFIG, producerProps.getOrDefault("delivery.timeout.ms", "30000"));
        properties.put(
                ProducerConfig.REQUEST_TIMEOUT_MS_CONFIG, producerProps.getOrDefault("request.timeout.ms", "10000"));

        properties.put(
                AbstractKafkaSchemaSerDeConfig.SCHEMA_REGISTRY_URL_CONFIG,
                kafkaProperties.getProperties().get("schema.registry.url"));

        return new DefaultKafkaProducerFactory<>(properties);
    }

    @Bean(PROCESSED_UPDATES_KAFKA_TEMPLATE)
    KafkaTemplate<Long, LinkUpdateEvent> processedUpdatesKafkaTemplate(
            ProducerFactory<Long, LinkUpdateEvent> processedUpdatesProducerFactory) {
        return new KafkaTemplate<>(processedUpdatesProducerFactory);
    }
}
