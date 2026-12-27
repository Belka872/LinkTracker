package backend.academy.linktracker.ai.service;

import static org.assertj.core.api.Assertions.assertThat;

import backend.academy.linktracker.ai.configuration.AiAgentProperties;
import backend.academy.linktracker.ai.dto.LinkUpdate;
import java.util.List;
import org.junit.jupiter.api.Test;

class UpdateFilterServiceTest {

    @Test
    void shouldFilterByStopWordIgnoringCase() {
        AiAgentProperties properties = properties();
        properties.getFiltering().setStopWords(List.of("Spam"));
        UpdateFilterService service = new UpdateFilterService(properties);

        assertThat(service.shouldProcess(update("This update contains spam marker", "dev")))
                .isFalse();
    }

    @Test
    void shouldFilterByExcludedAuthor() {
        AiAgentProperties properties = properties();
        properties.getFiltering().setExcludedAuthors(List.of("bot-user"));
        UpdateFilterService service = new UpdateFilterService(properties);

        assertThat(service.shouldProcess(update("Regular update with enough text", "bot-user")))
                .isFalse();
    }

    @Test
    void shouldFilterByMinLength() {
        AiAgentProperties properties = properties();
        properties.getFiltering().setMinLength(20);
        UpdateFilterService service = new UpdateFilterService(properties);

        assertThat(service.shouldProcess(update("too short", "dev"))).isFalse();
    }

    @Test
    void shouldProcessValidUpdate() {
        UpdateFilterService service = new UpdateFilterService(properties());

        assertThat(service.shouldProcess(update("Regular update with enough text", "dev")))
                .isTrue();
    }

    @Test
    void shouldHandleEmptyLists() {
        AiAgentProperties properties = properties();
        properties.getFiltering().setStopWords(List.of());
        properties.getFiltering().setExcludedAuthors(List.of());
        UpdateFilterService service = new UpdateFilterService(properties);

        assertThat(service.shouldProcess(update("Regular update with enough text", null)))
                .isTrue();
    }

    @Test
    void shouldNotFilterWhenStopWordIsPartOfLargerWord() {
        AiAgentProperties properties = properties();
        properties.getFiltering().setStopWords(List.of("ads"));
        UpdateFilterService service = new UpdateFilterService(properties);

        // "roads" contains "ads", but should not trigger filtering
        assertThat(service.shouldProcess(update("This update contains roads", "dev")))
                .isTrue();
    }

    private static AiAgentProperties properties() {
        AiAgentProperties properties = new AiAgentProperties();
        properties.getFiltering().setMinLength(5);
        return properties;
    }

    private static LinkUpdate update(String description, String author) {
        return new LinkUpdate(1L, "https://github.com/octocat/Hello-World", description, author, List.of(777L));
    }
}
