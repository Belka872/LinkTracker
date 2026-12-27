package backend.academy.linktracker.ai.service;

import static org.assertj.core.api.Assertions.assertThat;

import backend.academy.linktracker.ai.configuration.AiAgentProperties;
import backend.academy.linktracker.ai.dto.LinkUpdate;
import backend.academy.linktracker.ai.dto.Priority;
import java.util.List;
import org.junit.jupiter.api.Test;

class LinkUpdateProcessingServiceTest {

    @Test
    void shouldReturnEmptyWhenUpdateIsFiltered() {
        AiAgentProperties properties = new AiAgentProperties();
        properties.getFiltering().setMinLength(100);
        LinkUpdateProcessingService service = new LinkUpdateProcessingService(
                new UpdateFilterService(properties),
                text -> "summary",
                properties,
                new UpdatePrioritizationService(properties));

        assertThat(service.process(update("short"))).isEmpty();
    }

    @Test
    void shouldReturnProcessedUpdateWithHighPriorityAndSummarizedDescription() {
        AiAgentProperties properties = new AiAgentProperties();
        properties.getFiltering().setMinLength(1);
        properties.getSummarization().setThreshold(5);
        properties.getPrioritization().setHighKeywords(List.of("summary"));
        LinkUpdateProcessingService service = new LinkUpdateProcessingService(
                new UpdateFilterService(properties),
                text -> "summary",
                properties,
                new UpdatePrioritizationService(properties));

        var result = service.process(update("long enough text")).orElseThrow();

        assertThat(result.id()).isEqualTo(1L);
        assertThat(result.url()).isEqualTo("https://github.com/octocat/Hello-World");
        assertThat(result.description()).isEqualTo("summary");
        assertThat(result.tgChatIds()).containsExactly(777L);
        assertThat(result.priority()).isEqualTo(Priority.HIGH);
    }

    @Test
    void shouldReturnProcessedUpdateWithOriginalDescriptionWhenUnderThreshold() {
        AiAgentProperties properties = new AiAgentProperties();
        properties.getFiltering().setMinLength(1);
        properties.getSummarization().setThreshold(100);
        LinkUpdateProcessingService service = new LinkUpdateProcessingService(
                new UpdateFilterService(properties),
                text -> "summary",
                properties,
                new UpdatePrioritizationService(properties));

        var result = service.process(update("short description")).orElseThrow();

        assertThat(result.description()).isEqualTo("short description");
    }

    private static LinkUpdate update(String description) {
        return new LinkUpdate(1L, "https://github.com/octocat/Hello-World", description, "dev", List.of(777L));
    }
}
