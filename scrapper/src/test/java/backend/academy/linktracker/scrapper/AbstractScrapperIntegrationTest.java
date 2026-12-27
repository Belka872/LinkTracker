package backend.academy.linktracker.scrapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import backend.academy.linktracker.scrapper.controller.ScrapperController;
import backend.academy.linktracker.scrapper.dto.AddLinkRequest;
import backend.academy.linktracker.scrapper.dto.LinkUpdate;
import backend.academy.linktracker.scrapper.dto.ListLinksResponse;
import backend.academy.linktracker.scrapper.dto.RemoveLinkRequest;
import backend.academy.linktracker.scrapper.exceptions.ChatNotFoundException;
import backend.academy.linktracker.scrapper.repository.table.ChatsTableRepository;
import backend.academy.linktracker.scrapper.service.LinkUpdateJob;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

@ActiveProfiles("test")
abstract class AbstractScrapperIntegrationTest {
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    protected StubLinkClient stubLinkClient;

    @Autowired
    protected CapturingBotHttpClient botHttpClient;

    @Autowired
    protected ScrapperController scrapperController;

    @Autowired
    protected LinkUpdateJob linkUpdateJob;

    @Autowired
    protected ChatsTableRepository chatsTableRepository;

    @BeforeEach
    void cleanDatabase() {
        TestDatabaseCleaner.truncate(
                jdbcTemplate, "chat_tags, subscription_tags, subscription_filters, subscriptions, tags, links, chats");
        stubLinkClient.reset();
        botHttpClient.reset();
    }

    @Test
    void shouldUseExpectedRepositoryImplementation() {
        assertThat(AopUtils.getTargetClass(chatsTableRepository).getSimpleName())
                .startsWith(expectedRepositoryPrefix());
    }

    @Test
    void shouldAddAndGetLinks() {
        long chatId = 101L;
        URI link = URI.create("https://github.com/user/repo1");
        stubLinkClient.setLastUpdated(link, Instant.parse("2024-01-01T00:00:00Z"));

        assertThat(scrapperController.registerChat(chatId).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(scrapperController
                        .addLink(chatId, request(link, List.of("work")))
                        .getStatusCode())
                .isEqualTo(HttpStatus.OK);

        ListLinksResponse response = scrapperController.listLinks(chatId, null).getBody();
        assertThat(response).isNotNull();
        assertThat(response.size()).isEqualTo(1);
        assertThat(response.links().getFirst().url()).isEqualTo(link);
        assertThat(response.links().getFirst().tags()).containsExactly("work");
    }

    @Test
    void shouldAddAndDeleteLink() {
        long chatId = 102L;
        URI link = URI.create("https://github.com/user/repo2");
        stubLinkClient.setLastUpdated(link, Instant.parse("2024-01-01T00:00:00Z"));

        scrapperController.registerChat(chatId);
        scrapperController.addLink(chatId, request(link, List.of()));
        assertThat(scrapperController
                        .deleteLink(chatId, new RemoveLinkRequest(link))
                        .getStatusCode())
                .isEqualTo(HttpStatus.OK);

        ListLinksResponse response = scrapperController.listLinks(chatId, null).getBody();
        assertThat(response).isNotNull();
        assertThat(response.size()).isZero();
    }

    @Test
    void shouldNotDeleteLinkFromNonExistingChat() {
        long existingChatId = 103L;
        URI link = URI.create("https://github.com/user/repo3");
        stubLinkClient.setLastUpdated(link, Instant.parse("2024-01-01T00:00:00Z"));

        scrapperController.registerChat(existingChatId);
        scrapperController.addLink(existingChatId, request(link, List.of()));

        assertThatThrownBy(() -> scrapperController.deleteLink(999L, new RemoveLinkRequest(link)))
                .isInstanceOf(ChatNotFoundException.class);

        ListLinksResponse response =
                scrapperController.listLinks(existingChatId, null).getBody();
        assertThat(response).isNotNull();
        assertThat(response.size()).isEqualTo(1);
    }

    @Test
    void shouldNotAddLinkIntoNonExistingChat() {
        URI link = URI.create("https://github.com/user/repo4");
        stubLinkClient.setLastUpdated(link, Instant.parse("2024-01-01T00:00:00Z"));
        scrapperController.registerChat(104L);

        assertThatThrownBy(() -> scrapperController.addLink(2L, request(link, List.of("tag"))))
                .isInstanceOf(ChatNotFoundException.class);
    }

    @Test
    void shouldNotWorkWithDeletedChat() {
        long chatId = 105L;
        URI link = URI.create("https://github.com/user/repo5");
        stubLinkClient.setLastUpdated(link, Instant.parse("2024-01-01T00:00:00Z"));

        scrapperController.registerChat(chatId);
        assertThat(scrapperController.deleteChat(chatId).getStatusCode()).isEqualTo(HttpStatus.OK);

        assertThatThrownBy(() -> scrapperController.addLink(chatId, request(link, List.of())))
                .isInstanceOf(ChatNotFoundException.class);
    }

    @Test
    void shouldReturn404EquivalentWhenDeletingNonExistingChat() {
        assertThatThrownBy(() -> scrapperController.deleteChat(106L)).isInstanceOf(ChatNotFoundException.class);
    }

    @Test
    void shouldSendUpdatesOnlyToTrackedUsers() {
        long trackedChatId = 107L;
        long nonTrackedChatId = 108L;
        URI link = URI.create("https://github.com/user/repo6");

        stubLinkClient.setLastUpdated(link, Instant.parse("2024-01-01T00:00:00Z"));
        scrapperController.registerChat(trackedChatId);
        scrapperController.registerChat(nonTrackedChatId);
        scrapperController.addLink(trackedChatId, request(link, List.of()));

        stubLinkClient.setLastUpdated(link, Instant.parse("2024-01-02T00:00:00Z"));
        linkUpdateJob.run();

        assertThat(botHttpClient.updates()).hasSize(1);
        LinkUpdate update = botHttpClient.updates().getFirst();
        assertThat(update.tgChatIds()).containsExactly(trackedChatId);
        assertThat(update.tgChatIds()).doesNotContain(nonTrackedChatId);
        assertThat(update.description()).isNotBlank();
    }

    @Test
    void shouldHandleExternalApiErrorsWithoutCrash() {
        long chatId = 109L;
        URI link = URI.create("https://github.com/user/repo7");

        stubLinkClient.setLastUpdated(link, Instant.parse("2024-01-01T00:00:00Z"));
        scrapperController.registerChat(chatId);
        scrapperController.addLink(chatId, request(link, List.of()));

        stubLinkClient.setThrowOnGet(link, true);
        linkUpdateJob.run();

        assertThat(botHttpClient.updates()).hasSize(1);
        assertThat(botHttpClient.updates().getFirst().url()).isEqualTo(link);
        assertThat(botHttpClient.updates().getFirst().description()).contains("Не удалось обработать ссылку");
        assertThat(botHttpClient.updates().getFirst().tgChatIds()).containsExactly(chatId);
    }

    @Test
    void shouldProcessMultipleLinksInBatch() {
        long chatId = 110L;
        URI link1 = URI.create("https://github.com/user/repoA");
        URI link2 = URI.create("https://github.com/user/repoB");

        stubLinkClient.setLastUpdated(link1, Instant.parse("2024-01-01T00:00:00Z"));
        stubLinkClient.setLastUpdated(link2, Instant.parse("2024-01-01T00:00:00Z"));
        scrapperController.registerChat(chatId);
        scrapperController.addLink(chatId, request(link1, List.of()));
        scrapperController.addLink(chatId, request(link2, List.of()));

        stubLinkClient.setLastUpdated(link1, Instant.parse("2024-01-03T00:00:00Z"));
        stubLinkClient.setLastUpdated(link2, Instant.parse("2024-01-03T00:00:00Z"));
        linkUpdateJob.run();

        assertThat(botHttpClient.updates()).hasSize(2);
        List<URI> updatedUrls =
                botHttpClient.updates().stream().map(LinkUpdate::url).toList();
        assertThat(updatedUrls).containsExactlyInAnyOrder(link1, link2);
    }

    @Test
    void shouldIsolateErrorsAcrossLinks() {
        long chatId = 111L;
        URI failingLink = URI.create("https://github.com/user/failing");
        URI goodLink = URI.create("https://github.com/user/good");

        stubLinkClient.setLastUpdated(failingLink, Instant.parse("2024-01-01T00:00:00Z"));
        stubLinkClient.setLastUpdated(goodLink, Instant.parse("2024-01-01T00:00:00Z"));
        scrapperController.registerChat(chatId);
        scrapperController.addLink(chatId, request(failingLink, List.of()));
        scrapperController.addLink(chatId, request(goodLink, List.of()));

        stubLinkClient.setThrowOnGet(failingLink, true);
        stubLinkClient.setLastUpdated(goodLink, Instant.parse("2024-01-03T00:00:00Z"));
        linkUpdateJob.run();

        assertThat(botHttpClient.updates()).hasSize(2);
        assertThat(botHttpClient.updates().stream().map(LinkUpdate::url))
                .containsExactlyInAnyOrder(failingLink, goodLink);
        assertThat(botHttpClient.updates().stream()
                        .filter(update -> update.url().equals(goodLink))
                        .findFirst()
                        .orElseThrow()
                        .description())
                .contains("Test update");
        assertThat(botHttpClient.updates().stream()
                        .filter(update -> update.url().equals(failingLink))
                        .findFirst()
                        .orElseThrow()
                        .description())
                .contains("Не удалось обработать ссылку");
    }

    @Test
    void shouldRetryUpdateAfterNotificationFailure() {
        long chatId = 112L;
        URI link = URI.create("https://github.com/user/retry");

        stubLinkClient.setLastUpdated(link, Instant.parse("2024-01-01T00:00:00Z"));
        scrapperController.registerChat(chatId);
        scrapperController.addLink(chatId, request(link, List.of()));

        stubLinkClient.setLastUpdated(link, Instant.parse("2024-01-03T00:00:00Z"));
        botHttpClient.setFailOnSend(true);

        linkUpdateJob.run();

        assertThat(botHttpClient.updates()).isEmpty();

        botHttpClient.setFailOnSend(false);
        linkUpdateJob.run();

        assertThat(botHttpClient.updates()).hasSize(1);
        assertThat(botHttpClient.updates().getFirst().url()).isEqualTo(link);
        assertThat(botHttpClient.updates().getFirst().tgChatIds()).containsExactly(chatId);
    }

    private AddLinkRequest request(URI link, List<String> tags) {
        return new AddLinkRequest(link, tags, List.of("type=repo"));
    }

    protected abstract String expectedRepositoryPrefix();
}
