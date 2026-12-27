package backend.academy.linktracker.scrapper.configuration;

import backend.academy.linktracker.scrapper.client.BotHttpClient;
import backend.academy.linktracker.scrapper.client.GithubHttpClient;
import backend.academy.linktracker.scrapper.client.StackoverflowHttpClient;
import backend.academy.linktracker.scrapper.properties.BotClientProperties;
import backend.academy.linktracker.scrapper.properties.GithubProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;

@Configuration
public class ClientConfiguration {
    private final ClientHttpRequestFactory requestFactory;

    public ClientConfiguration() {
        this.requestFactory = null;
    }

    @Autowired
    public ClientConfiguration(ClientHttpRequestFactory requestFactory) {
        this.requestFactory = requestFactory;
    }

    @Bean
    public GithubHttpClient githubHttpClient(
            RestClient.Builder builder, GithubProperties githubProperties, HttpClientFactory httpClientFactory) {
        RestClient.Builder restClientBuilder = configure(builder).baseUrl("https://api.github.com");
        if (StringUtils.hasText(githubProperties.getToken())) {
            restClientBuilder.defaultHeader("Authorization", "Bearer " + githubProperties.getToken());
        }
        return httpClientFactory.create(restClientBuilder.build(), GithubHttpClient.class);
    }

    @Bean
    public StackoverflowHttpClient stackoverflowHttpClient(
            RestClient.Builder builder, HttpClientFactory httpClientFactory) {
        RestClient restClient =
                configure(builder).baseUrl("https://api.stackexchange.com/2.3").build();
        return httpClientFactory.create(restClient, StackoverflowHttpClient.class);
    }

    @Bean
    public BotHttpClient botHttpClient(
            RestClient.Builder builder, BotClientProperties properties, HttpClientFactory httpClientFactory) {
        RestClient restClient =
                configure(builder).baseUrl(properties.getBaseUrl()).build();
        return httpClientFactory.create(restClient, BotHttpClient.class);
    }

    private RestClient.Builder configure(RestClient.Builder builder) {
        if (requestFactory == null) {
            return builder;
        }
        return builder.requestFactory(requestFactory);
    }
}
