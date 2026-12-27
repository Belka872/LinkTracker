package backend.academy.linktracker.bot.properties;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@ConfigurationProperties(prefix = "app.kafka.link-updates")
@Validated
@Getter
@Setter
public class LinkUpdatesKafkaProperties {

    private boolean enabled = true;

    @NotBlank
    private String topic = "link.processed-updates";

    @NotBlank
    private String dltTopic = "link.processed-updates-dlt";

    @Min(1)
    private int partitions = 3;

    @Min(1)
    private short replicas = 3;

    @NotBlank
    private String consumerGroup = "bot-link-updates-consumer";

    @Min(1)
    private int concurrency = 3;

    @Min(1)
    private int retryAttempts = 3;

    @Min(0)
    private long retryDelayMs = 1000;
}
