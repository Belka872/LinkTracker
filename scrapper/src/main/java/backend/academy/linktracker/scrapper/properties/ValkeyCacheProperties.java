package backend.academy.linktracker.scrapper.properties;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.Duration;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@ConfigurationProperties(prefix = "app.valkey.cache")
@Validated
@Getter
@Setter
public class ValkeyCacheProperties {

    @NotNull
    private Duration listLinksTtl = Duration.ofMinutes(10);

    private boolean enabled = true;

    private boolean clientSideEnabled = false;

    @Positive
    private long clientSideMaxSize = 10_000;
}
