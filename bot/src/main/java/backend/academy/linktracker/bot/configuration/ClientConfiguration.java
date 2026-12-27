package backend.academy.linktracker.bot.configuration;

import backend.academy.linktracker.bot.client.ScrapperHttpClient;
import backend.academy.linktracker.bot.properties.ScrapperClientProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

@Configuration
public class ClientConfiguration {

    @Bean
    public ScrapperHttpClient scrapperHttpClient(RestClient.Builder builder, ScrapperClientProperties properties) {
        RestClient restClient = builder.baseUrl(properties.getBaseUrl())
                .defaultHeader("X-Source", "bot")
                .build();
        HttpServiceProxyFactory factory = HttpServiceProxyFactory.builderFor(RestClientAdapter.create(restClient))
                .build();
        return factory.createClient(ScrapperHttpClient.class);
    }
}
