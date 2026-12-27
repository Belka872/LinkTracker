package backend.academy.linktracker.ai.configuration;

import java.util.Map;
import org.apache.kafka.clients.admin.AdminClientConfig;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaAdmin;

@Configuration
@ConditionalOnProperty(prefix = "app.kafka.raw-updates", name = "enabled", havingValue = "true", matchIfMissing = true)
public class KafkaTopicConfiguration {

    @Bean
    @ConditionalOnMissingBean
    KafkaAdmin kafkaAdmin(@Value("${spring.kafka.bootstrap-servers}") String bootstrapServers) {
        KafkaAdmin kafkaAdmin = new KafkaAdmin(Map.of(AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers));
        kafkaAdmin.setFatalIfBrokerNotAvailable(false);
        return kafkaAdmin;
    }

    @Bean
    KafkaAdmin.NewTopics aiAgentTopics(
            RawUpdatesKafkaProperties rawUpdatesProperties,
            ProcessedUpdatesKafkaProperties processedUpdatesProperties) {
        return new KafkaAdmin.NewTopics(
                new NewTopic(
                        rawUpdatesProperties.getTopic(),
                        processedUpdatesProperties.getPartitions(),
                        processedUpdatesProperties.getReplicas()),
                new NewTopic(
                        rawUpdatesProperties.getDltTopic(),
                        processedUpdatesProperties.getPartitions(),
                        processedUpdatesProperties.getReplicas()),
                new NewTopic(
                        processedUpdatesProperties.getTopic(),
                        processedUpdatesProperties.getPartitions(),
                        processedUpdatesProperties.getReplicas()));
    }
}
