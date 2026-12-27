package backend.academy.linktracker.scrapper.configuration;

import org.springframework.boot.autoconfigure.condition.AnyNestedCondition;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

public class KafkaNotificationsEnabledCondition extends AnyNestedCondition {

    public KafkaNotificationsEnabledCondition() {
        super(ConfigurationPhase.REGISTER_BEAN);
    }

    @ConditionalOnProperty(
            prefix = "app.notifications",
            name = "strategy",
            havingValue = "kafka",
            matchIfMissing = true)
    static class KafkaStrategy {}

    @ConditionalOnProperty(prefix = "app.notifications", name = "kafka-fallback-enabled", havingValue = "true")
    static class KafkaFallbackEnabled {}
}
