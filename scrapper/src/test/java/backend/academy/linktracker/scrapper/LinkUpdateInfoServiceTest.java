package backend.academy.linktracker.scrapper;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withBadRequest;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import backend.academy.linktracker.scrapper.client.GithubHttpClient;
import backend.academy.linktracker.scrapper.client.GithubLinkClient;
import backend.academy.linktracker.scrapper.client.StackoverflowHttpClient;
import backend.academy.linktracker.scrapper.client.StackoverflowLinkClient;
import backend.academy.linktracker.scrapper.configuration.ClientConfiguration;
import backend.academy.linktracker.scrapper.configuration.HttpClientFactory;
import backend.academy.linktracker.scrapper.properties.GithubProperties;
import backend.academy.linktracker.scrapper.properties.StackoverflowProperties;
import backend.academy.linktracker.scrapper.service.LinkMessageFormatter;
import java.net.URI;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

class LinkUpdateInfoServiceTest {

    private final ClientConfiguration clientConfiguration = new ClientConfiguration();
    private final HttpClientFactory httpClientFactory = new HttpClientFactory();
    private final LinkMessageFormatter formatter = new LinkMessageFormatter();

    @Test
    void shouldPropagateGithubNon2xxResponseAsClientError() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://api.github.com");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        GithubLinkClient client = new GithubLinkClient(githubHttpClient(builder), formatter);

        server.expect(requestTo("https://api.github.com/repos/octocat/Hello-World"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withServerError());

        assertThatThrownBy(() -> client.getLastUpdatedAt(URI.create("https://github.com/octocat/Hello-World")))
                .isInstanceOf(RestClientResponseException.class);
    }

    @Test
    void shouldFailOnGithubMalformedBody() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://api.github.com");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        GithubLinkClient client = new GithubLinkClient(githubHttpClient(builder), formatter);

        server.expect(requestTo("https://api.github.com/repos/octocat/Hello-World"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("{\"pushed_at\":{\"nested\":1}}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.getLastUpdatedAt(URI.create("https://github.com/octocat/Hello-World")))
                .isInstanceOf(RestClientException.class);
    }

    @Test
    void shouldPropagateStackoverflowNon2xxResponseAsClientError() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://api.stackexchange.com/2.3");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        StackoverflowLinkClient client =
                new StackoverflowLinkClient(stackoverflowHttpClient(builder), new StackoverflowProperties(), formatter);

        server.expect(requestTo("https://api.stackexchange.com/2.3/questions/123?site=stackoverflow"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withBadRequest());

        assertThatThrownBy(() -> client.getLastUpdatedAt(URI.create("https://stackoverflow.com/questions/123/test")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldFailOnStackoverflowMalformedBody() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://api.stackexchange.com/2.3");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        StackoverflowLinkClient client =
                new StackoverflowLinkClient(stackoverflowHttpClient(builder), new StackoverflowProperties(), formatter);

        server.expect(requestTo("https://api.stackexchange.com/2.3/questions/123?site=stackoverflow"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("{\"items\":\"oops\"}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.getLastUpdatedAt(URI.create("https://stackoverflow.com/questions/123/test")))
                .isInstanceOf(RestClientException.class);
    }

    private GithubHttpClient githubHttpClient(RestClient.Builder builder) {
        return clientConfiguration.githubHttpClient(builder, new GithubProperties(), httpClientFactory);
    }

    private StackoverflowHttpClient stackoverflowHttpClient(RestClient.Builder builder) {
        return clientConfiguration.stackoverflowHttpClient(builder, httpClientFactory);
    }
}
