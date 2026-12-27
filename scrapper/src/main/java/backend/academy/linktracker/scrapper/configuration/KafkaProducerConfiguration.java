package backend.academy.linktracker.scrapper.configuration;

import backend.academy.linktracker.notification.LinkUpdateEvent;
import io.confluent.kafka.serializers.AbstractKafkaSchemaSerDeConfig;
import io.confluent.kafka.serializers.KafkaAvroSerializer;
import java.util.HashMap;
import java.util.Map;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.LongSerializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;

@Configuration
@Conditional(KafkaNotificationsEnabledCondition.class)
public class KafkaProducerConfiguration {
    public static final String LINK_UPDATES_KAFKA_TEMPLATE = "linkUpdatesKafkaTemplate";

    @Bean
    public ProducerFactory<Long, LinkUpdateEvent> linkUpdatesProducerFactory(
            @Value("${spring.kafka.bootstrap-servers}") String bootstrapServers,
            @Value("${spring.kafka.properties.schema.registry.url}") String schemaRegistryUrl,
            @Value("${spring.kafka.producer.properties.acks:all}") String acks,
            @Value("${spring.kafka.producer.properties.enable.idempotence:true}") boolean enableIdempotence,
            @Value("${spring.kafka.producer.properties.linger.ms:100}") int lingerMs,
            @Value("${spring.kafka.producer.properties.delivery.timeout.ms:30000}") int deliveryTimeoutMs,
            @Value("${spring.kafka.producer.properties.request.timeout.ms:10000}") int requestTimeoutMs) {
        Map<String, Object> properties = new HashMap<>();
        properties.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        properties.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, LongSerializer.class);
        properties.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, KafkaAvroSerializer.class);
        properties.put(ProducerConfig.ACKS_CONFIG, acks);
        properties.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, enableIdempotence);
        properties.put(ProducerConfig.LINGER_MS_CONFIG, lingerMs);
        properties.put(ProducerConfig.DELIVERY_TIMEOUT_MS_CONFIG, deliveryTimeoutMs);
        properties.put(ProducerConfig.REQUEST_TIMEOUT_MS_CONFIG, requestTimeoutMs);
        properties.put(AbstractKafkaSchemaSerDeConfig.SCHEMA_REGISTRY_URL_CONFIG, schemaRegistryUrl);

        return new DefaultKafkaProducerFactory<>(properties);
    }

    @Bean(LINK_UPDATES_KAFKA_TEMPLATE)
    public KafkaTemplate<Long, LinkUpdateEvent> linkUpdatesKafkaTemplate(
            ProducerFactory<Long, LinkUpdateEvent> linkUpdatesProducerFactory) {
        return new KafkaTemplate<>(linkUpdatesProducerFactory);
    }
}
