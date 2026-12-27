package backend.academy.linktracker.scrapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withBadRequest;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import backend.academy.linktracker.scrapper.client.StackoverflowHttpClient;
import backend.academy.linktracker.scrapper.client.StackoverflowLinkClient;
import backend.academy.linktracker.scrapper.configuration.ClientConfiguration;
import backend.academy.linktracker.scrapper.configuration.HttpClientFactory;
import backend.academy.linktracker.scrapper.links.LinkCheckResult;
import backend.academy.linktracker.scrapper.links.UpdateType;
import backend.academy.linktracker.scrapper.properties.StackoverflowProperties;
import backend.academy.linktracker.scrapper.service.LinkMessageFormatter;
import java.net.URI;
import java.time.Instant;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class StackoverflowLinkClientCheckUpdatesTest {

    private final ClientConfiguration clientConfiguration = new ClientConfiguration();
    private final HttpClientFactory httpClientFactory = new HttpClientFactory();
    private final LinkMessageFormatter formatter = new LinkMessageFormatter();

    @Test
    void shouldDetectNewAnswer() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://api.stackexchange.com/2.3");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        StackoverflowLinkClient client = createClient(builder);

        server.expect(requestTo(Matchers.startsWith("https://api.stackexchange.com/2.3/questions/123?")))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        {"items":[{"question_id":123,"title":"How to sort in Java?","last_activity_date":1706745600}]}
                        """, MediaType.APPLICATION_JSON));

        server.expect(requestTo(Matchers.startsWith("https://api.stackexchange.com/2.3/questions/123/answers?")))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        {"items":[{"answer_id":1,"owner":{"display_name":"user1"},"creation_date":1706745700,"body":"<p>Use Collections.sort()</p>"}]}
                        """, MediaType.APPLICATION_JSON));

        server.expect(requestTo(Matchers.startsWith("https://api.stackexchange.com/2.3/questions/123/comments?")))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("{\"items\":[]}", MediaType.APPLICATION_JSON));

        LinkCheckResult result = client.checkForUpdates(
                URI.create("https://stackoverflow.com/questions/123/how-to-sort"),
                Instant.parse("2024-01-01T00:00:00Z"));

        assertThat(result.hasUpdates()).isTrue();
        assertThat(result.entries()).hasSize(1);
        assertThat(result.entries().get(0).type()).isEqualTo(UpdateType.NEW_ANSWER);
        assertThat(result.entries().get(0).title()).isEqualTo("How to sort in Java?");
        assertThat(result.entries().get(0).author()).isEqualTo("user1");
        assertThat(result.entries().get(0).preview()).isEqualTo("Use Collections.sort()");
    }

    @Test
    void shouldDetectNewComment() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://api.stackexchange.com/2.3");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        StackoverflowLinkClient client = createClient(builder);

        server.expect(requestTo(Matchers.startsWith("https://api.stackexchange.com/2.3/questions/123?")))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        {"items":[{"question_id":123,"title":"Java question","last_activity_date":1706745600}]}
                        """, MediaType.APPLICATION_JSON));

        server.expect(requestTo(Matchers.startsWith("https://api.stackexchange.com/2.3/questions/123/answers?")))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("{\"items\":[]}", MediaType.APPLICATION_JSON));

        server.expect(requestTo(Matchers.startsWith("https://api.stackexchange.com/2.3/questions/123/comments?")))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        {"items":[{"comment_id":1,"owner":{"display_name":"commenter"},"creation_date":1706745700,"body":"Please clarify"}]}
                        """, MediaType.APPLICATION_JSON));

        LinkCheckResult result = client.checkForUpdates(
                URI.create("https://stackoverflow.com/questions/123/test"), Instant.parse("2024-01-01T00:00:00Z"));

        assertThat(result.hasUpdates()).isTrue();
        assertThat(result.entries()).hasSize(1);
        assertThat(result.entries().get(0).type()).isEqualTo(UpdateType.NEW_COMMENT);
        assertThat(result.entries().get(0).author()).isEqualTo("commenter");
    }

    @Test
    void shouldUseUnknownAuthorWhenStackoverflowOwnerMissing() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://api.stackexchange.com/2.3");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        StackoverflowLinkClient client = createClient(builder);

        server.expect(requestTo(Matchers.startsWith("https://api.stackexchange.com/2.3/questions/123?")))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        {"items":[{"question_id":123,"title":"Java question","last_activity_date":1706745600}]}
                        """, MediaType.APPLICATION_JSON));

        server.expect(requestTo(Matchers.startsWith("https://api.stackexchange.com/2.3/questions/123/answers?")))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        {"items":[{"answer_id":1,"owner":null,"creation_date":1706745700,"body":"<p>Anonymous</p>"}]}
                        """, MediaType.APPLICATION_JSON));

        server.expect(requestTo(Matchers.startsWith("https://api.stackexchange.com/2.3/questions/123/comments?")))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("{\"items\":[]}", MediaType.APPLICATION_JSON));

        LinkCheckResult result = client.checkForUpdates(
                URI.create("https://stackoverflow.com/questions/123/test"), Instant.parse("2024-01-01T00:00:00Z"));

        assertThat(result.entries()).hasSize(1);
        assertThat(result.entries().get(0).author()).isEqualTo("unknown");
    }

    @Test
    void shouldReturnNoUpdatesWhenNoNewAnswersOrComments() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://api.stackexchange.com/2.3");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        StackoverflowLinkClient client = createClient(builder);

        server.expect(requestTo(Matchers.startsWith("https://api.stackexchange.com/2.3/questions/123?")))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        {"items":[{"question_id":123,"title":"Java question","last_activity_date":1706745600}]}
                        """, MediaType.APPLICATION_JSON));

        server.expect(requestTo(Matchers.startsWith("https://api.stackexchange.com/2.3/questions/123/answers?")))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("{\"items\":[]}", MediaType.APPLICATION_JSON));

        server.expect(requestTo(Matchers.startsWith("https://api.stackexchange.com/2.3/questions/123/comments?")))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("{\"items\":[]}", MediaType.APPLICATION_JSON));

        LinkCheckResult result = client.checkForUpdates(
                URI.create("https://stackoverflow.com/questions/123/test"), Instant.parse("2024-01-01T00:00:00Z"));

        assertThat(result.hasUpdates()).isFalse();
        assertThat(result.entries()).isEmpty();
    }

    @Test
    void shouldStripHtmlFromAnswerBody() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://api.stackexchange.com/2.3");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        StackoverflowLinkClient client = createClient(builder);

        String longHtmlBody = "<p>" + "X".repeat(250) + "</p>";

        server.expect(requestTo(Matchers.startsWith("https://api.stackexchange.com/2.3/questions/123?")))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        {"items":[{"question_id":123,"title":"Q","last_activity_date":1706745600}]}
                        """, MediaType.APPLICATION_JSON));

        server.expect(requestTo(Matchers.startsWith("https://api.stackexchange.com/2.3/questions/123/answers?")))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(
                        "{\"items\":[{\"answer_id\":1,\"owner\":{\"display_name\":\"u\"},\"creation_date\":1706745700,\"body\":\""
                                + longHtmlBody + "\"}]}",
                        MediaType.APPLICATION_JSON));

        server.expect(requestTo(Matchers.startsWith("https://api.stackexchange.com/2.3/questions/123/comments?")))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("{\"items\":[]}", MediaType.APPLICATION_JSON));

        LinkCheckResult result = client.checkForUpdates(
                URI.create("https://stackoverflow.com/questions/123/test"), Instant.parse("2024-01-01T00:00:00Z"));

        assertThat(result.entries().get(0).preview()).doesNotContain("<p>");
        assertThat(result.entries().get(0).preview()).hasSize(203); // 200 + "..."
        assertThat(result.entries().get(0).preview()).endsWith("...");
    }

    @Test
    void shouldThrowOnBadRequest() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://api.stackexchange.com/2.3");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        StackoverflowLinkClient client = createClient(builder);

        server.expect(requestTo(Matchers.startsWith("https://api.stackexchange.com/2.3/questions/123?")))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withBadRequest());

        assertThatThrownBy(() -> client.checkForUpdates(
                        URI.create("https://stackoverflow.com/questions/123/test"),
                        Instant.parse("2024-01-01T00:00:00Z")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private StackoverflowLinkClient createClient(RestClient.Builder builder) {
        StackoverflowHttpClient httpClient = clientConfiguration.stackoverflowHttpClient(builder, httpClientFactory);
        return new StackoverflowLinkClient(httpClient, new StackoverflowProperties(), formatter);
    }
}
