package backend.academy.linktracker.scrapper.properties;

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

    @NotBlank
    private String topic = "link.raw-updates";

    @NotBlank
    private String dltTopic = "link.raw-updates-dlt";

    @Min(1)
    private int partitions = 3;

    @Min(1)
    private short replicas = 3;
}
