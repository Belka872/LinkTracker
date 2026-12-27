package backend.academy.linktracker.scrapper.properties;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.persistence")
@Getter
@Setter
public class PersistenceProperties {
    private AccessType accessType = AccessType.SQL;
}
