package backend.academy.linktracker.scrapper.properties;

import jakarta.validation.constraints.Min;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@ConfigurationProperties(prefix = "app.outbox")
@Validated
@Getter
@Setter
public class OutboxProperties {

    @Min(1)
    private int batchSize = 100;

    @Min(0)
    private long publishDelayMs = 1000;

    @Min(0)
    private long retryDelayMs = 5000;

    @Min(1)
    private int maxAttempts = 5;
}
