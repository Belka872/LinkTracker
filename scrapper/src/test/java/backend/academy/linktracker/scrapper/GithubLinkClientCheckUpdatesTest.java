package backend.academy.linktracker.scrapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServiceUnavailable;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import backend.academy.linktracker.scrapper.client.GithubHttpClient;
import backend.academy.linktracker.scrapper.client.GithubLinkClient;
import backend.academy.linktracker.scrapper.configuration.ClientConfiguration;
import backend.academy.linktracker.scrapper.configuration.HttpClientFactory;
import backend.academy.linktracker.scrapper.links.LinkCheckResult;
import backend.academy.linktracker.scrapper.links.UpdateType;
import backend.academy.linktracker.scrapper.properties.GithubProperties;
import backend.academy.linktracker.scrapper.service.LinkMessageFormatter;
import java.net.URI;
import java.time.Instant;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

class GithubLinkClientCheckUpdatesTest {

    private final ClientConfiguration clientConfiguration = new ClientConfiguration();
    private final HttpClientFactory httpClientFactory = new HttpClientFactory();
    private final LinkMessageFormatter formatter = new LinkMessageFormatter();

    @Test
    void shouldDetectNewIssue() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://api.github.com");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        GithubLinkClient client = new GithubLinkClient(githubHttpClient(builder), formatter);

        String json = """
                [
                  {
                    "number": 1,
                    "title": "Bug fix",
                    "user": {"login": "octocat"},
                    "created_at": "2024-02-01T00:00:00Z",
                    "body": "Some bug description",
                    "html_url": "https://github.com/octocat/Hello-World/issues/1",
                    "pull_request": null
                  }
                ]
                """;

        server.expect(requestTo(Matchers.startsWith("https://api.github.com/repos/octocat/Hello-World/issues?")))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(json, MediaType.APPLICATION_JSON));

        LinkCheckResult result = client.checkForUpdates(
                URI.create("https://github.com/octocat/Hello-World"), Instant.parse("2024-01-01T00:00:00Z"));

        assertThat(result.hasUpdates()).isTrue();
        assertThat(result.entries()).hasSize(1);
        assertThat(result.entries().get(0).type()).isEqualTo(UpdateType.NEW_ISSUE);
        assertThat(result.entries().get(0).title()).isEqualTo("Bug fix");
        assertThat(result.entries().get(0).author()).isEqualTo("octocat");
        assertThat(result.entries().get(0).preview()).isEqualTo("Some bug description");
    }

    @Test
    void shouldDetectNewPullRequest() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://api.github.com");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        GithubLinkClient client = new GithubLinkClient(githubHttpClient(builder), formatter);

        String json = """
                [
                  {
                    "number": 2,
                    "title": "Feature X",
                    "user": {"login": "dev"},
                    "created_at": "2024-02-01T00:00:00Z",
                    "body": "Implements feature X",
                    "html_url": "https://github.com/octocat/Hello-World/pull/2",
                    "pull_request": {"url": "https://api.github.com/repos/octocat/Hello-World/pulls/2"}
                  }
                ]
                """;

        server.expect(requestTo(Matchers.startsWith("https://api.github.com/repos/octocat/Hello-World/issues?")))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(json, MediaType.APPLICATION_JSON));

        LinkCheckResult result = client.checkForUpdates(
                URI.create("https://github.com/octocat/Hello-World"), Instant.parse("2024-01-01T00:00:00Z"));

        assertThat(result.hasUpdates()).isTrue();
        assertThat(result.entries()).hasSize(1);
        assertThat(result.entries().get(0).type()).isEqualTo(UpdateType.NEW_PR);
        assertThat(result.entries().get(0).title()).isEqualTo("Feature X");
    }

    @Test
    void shouldUseUnknownAuthorWhenGithubUserMissing() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://api.github.com");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        GithubLinkClient client = new GithubLinkClient(githubHttpClient(builder), formatter);

        String json = """
                [
                  {
                    "number": 3,
                    "title": "Anonymous issue",
                    "user": null,
                    "created_at": "2024-02-01T00:00:00Z",
                    "body": "No author available",
                    "html_url": "https://github.com/octocat/Hello-World/issues/3",
                    "pull_request": null
                  }
                ]
                """;

        server.expect(requestTo(Matchers.startsWith("https://api.github.com/repos/octocat/Hello-World/issues?")))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(json, MediaType.APPLICATION_JSON));

        LinkCheckResult result = client.checkForUpdates(
                URI.create("https://github.com/octocat/Hello-World"), Instant.parse("2024-01-01T00:00:00Z"));

        assertThat(result.entries()).hasSize(1);
        assertThat(result.entries().get(0).author()).isEqualTo("unknown");
    }

    @Test
    void shouldReturnNoUpdatesWhenEmpty() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://api.github.com");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        GithubLinkClient client = new GithubLinkClient(githubHttpClient(builder), formatter);

        server.expect(requestTo(Matchers.startsWith("https://api.github.com/repos/octocat/Hello-World/issues?")))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("[]", MediaType.APPLICATION_JSON));

        LinkCheckResult result = client.checkForUpdates(
                URI.create("https://github.com/octocat/Hello-World"), Instant.parse("2024-01-01T00:00:00Z"));

        assertThat(result.hasUpdates()).isFalse();
        assertThat(result.entries()).isEmpty();
    }

    @Test
    void shouldThrowOnServerError() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://api.github.com");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        GithubLinkClient client = new GithubLinkClient(githubHttpClient(builder), formatter);

        server.expect(requestTo(Matchers.startsWith("https://api.github.com/repos/octocat/Hello-World/issues?")))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withServiceUnavailable());

        assertThatThrownBy(() -> client.checkForUpdates(
                        URI.create("https://github.com/octocat/Hello-World"), Instant.parse("2024-01-01T00:00:00Z")))
                .isInstanceOf(RestClientResponseException.class);
    }

    @Test
    void shouldTruncateBodyLongerThan200Chars() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://api.github.com");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        GithubLinkClient client = new GithubLinkClient(githubHttpClient(builder), formatter);

        String longBody = "A".repeat(300);
        String json = """
                [
                  {
                    "number": 1,
                    "title": "Title",
                    "user": {"login": "author"},
                    "created_at": "2024-02-01T00:00:00Z",
                    "body": "%s",
                    "html_url": "https://github.com/octocat/Hello-World/issues/1",
                    "pull_request": null
                  }
                ]
                """.formatted(longBody);

        server.expect(requestTo(Matchers.startsWith("https://api.github.com/repos/octocat/Hello-World/issues?")))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(json, MediaType.APPLICATION_JSON));

        LinkCheckResult result = client.checkForUpdates(
                URI.create("https://github.com/octocat/Hello-World"), Instant.parse("2024-01-01T00:00:00Z"));

        assertThat(result.entries().get(0).preview()).hasSize(203); // 200 + "..."
        assertThat(result.entries().get(0).preview()).endsWith("...");
    }

    @Test
    void shouldAdvanceCursorButNotNotifyForOldIssueUpdatedAfterSince() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://api.github.com");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        GithubLinkClient client = new GithubLinkClient(githubHttpClient(builder), formatter);

        String json = """
                [
                  {
                    "number": 5,
                    "title": "Old issue",
                    "user": {"login": "someone"},
                    "created_at": "2023-12-01T00:00:00Z",
                    "updated_at": "2024-02-01T00:00:00Z",
                    "body": "Old content",
                    "html_url": "https://github.com/octocat/Hello-World/issues/5",
                    "pull_request": null
                  }
                ]
                """;

        server.expect(requestTo(Matchers.startsWith("https://api.github.com/repos/octocat/Hello-World/issues?")))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(json, MediaType.APPLICATION_JSON));

        LinkCheckResult result = client.checkForUpdates(
                URI.create("https://github.com/octocat/Hello-World"), Instant.parse("2024-01-01T00:00:00Z"));

        assertThat(result.hasUpdates()).isTrue(); // cursor should advance to avoid re-fetching
        assertThat(result.entries()).isEmpty(); // but no notification sent
        assertThat(result.newLastUpdatedAt()).isEqualTo(Instant.parse("2024-02-01T00:00:01Z"));
    }

    private GithubHttpClient githubHttpClient(RestClient.Builder builder) {
        return clientConfiguration.githubHttpClient(builder, new GithubProperties(), httpClientFactory);
    }
}
