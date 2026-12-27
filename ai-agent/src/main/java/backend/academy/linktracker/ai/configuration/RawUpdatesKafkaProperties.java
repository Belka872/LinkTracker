package backend.academy.linktracker.ai.configuration;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@ConfigurationProperties(prefix = "app.kafka.raw-updates")
@Validated
@Getter
@Setter
public class RawUpdatesKafkaProperties {

    private boolean enabled = true;

    @NotBlank
    private String topic = "link.raw-updates";

    @NotBlank
    private String dltTopic = "link.raw-updates-dlt";

    @NotBlank
    private String consumerGroup = "ai-agent-raw-updates-consumer";

    @Min(1)
    private int concurrency = 3;

    @Min(1)
    private int retryAttempts = 3;

    @Min(0)
    private long retryDelayMs = 1000;
}
