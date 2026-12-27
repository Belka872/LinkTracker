package backend.academy.linktracker.scrapper;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;

@TestConfiguration(proxyBeanMethods = false)
class PersistenceTestConfiguration {

    @Bean
    @Primary
    @Order(Ordered.HIGHEST_PRECEDENCE)
    StubLinkClient stubLinkClient() {
        return new StubLinkClient();
    }

    @Bean
    @Primary
    CapturingBotHttpClient capturingBotHttpClient() {
        return new CapturingBotHttpClient();
    }
}
