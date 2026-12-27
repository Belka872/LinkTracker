package backend.academy.linktracker.scrapper.properties;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.Duration;
import java.util.List;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@ConfigurationProperties(prefix = "app.rate-limiting")
@Validated
@Getter
@Setter
public class RateLimitingProperties {
    private boolean enabled = true;

    @Positive
    private int limitForPeriod = 60;

    @NotNull
    private Duration limitRefreshPeriod = Duration.ofMinutes(1);

    @NotNull
    private Duration timeoutDuration = Duration.ZERO;

    @Positive
    private long maxIpCacheSize = 10_000;

    private List<String> excludedPaths =
            List.of("/actuator/**", "/metrics", "/health", "/swagger-ui/**", "/v3/api-docs/**");
}
