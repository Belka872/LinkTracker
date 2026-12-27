package backend.academy.linktracker.ai.configuration;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@ConfigurationProperties(prefix = "app.kafka.processed-updates")
@Validated
@Getter
@Setter
public class ProcessedUpdatesKafkaProperties {

    @NotBlank
    private String topic = "link.processed-updates";

    @Min(1)
    private int partitions = 3;

    @Min(1)
    private short replicas = 3;
}
