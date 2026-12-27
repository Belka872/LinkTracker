package backend.academy.linktracker.ai.service;

import static org.assertj.core.api.Assertions.assertThat;

import backend.academy.linktracker.ai.configuration.AiAgentProperties;
import backend.academy.linktracker.ai.dto.Priority;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class UpdatePrioritizationServiceTest {

    private UpdatePrioritizationService service;
    private AiAgentProperties properties;

    @BeforeEach
    void setUp() {
        properties = new AiAgentProperties();
        properties.getPrioritization().setHighKeywords(List.of("critical", "urgent", "breaking", "security"));
        properties.getPrioritization().setLowKeywords(List.of("minor", "typo", "chore", "docs"));
        service = new UpdatePrioritizationService(properties);
    }

    @Test
    void shouldReturnHighWhenTextContainsHighKeywords() {
        assertThat(service.determinePriority("We found a critical bug in the system"))
                .isEqualTo(Priority.HIGH);
        assertThat(service.determinePriority("This is an urgent security issue"))
                .isEqualTo(Priority.HIGH);
        assertThat(service.determinePriority("A breaking change is merged")).isEqualTo(Priority.HIGH);
    }

    @Test
    void shouldReturnLowWhenTextContainsLowKeywordsAndNoHighKeywords() {
        assertThat(service.determinePriority("Minor layout fixes")).isEqualTo(Priority.LOW);
        assertThat(service.determinePriority("Fixed typo in Readme.md")).isEqualTo(Priority.LOW);
        assertThat(service.determinePriority("Clean up build script (chore)")).isEqualTo(Priority.LOW);
        assertThat(service.determinePriority("Updated the docs")).isEqualTo(Priority.LOW);
    }

    @Test
    void shouldReturnMediumWhenTextContainsNoKeywords() {
        assertThat(service.determinePriority("Regular feature addition to project"))
                .isEqualTo(Priority.MEDIUM);
        assertThat(service.determinePriority("")).isEqualTo(Priority.MEDIUM);
        assertThat(service.determinePriority(null)).isEqualTo(Priority.MEDIUM);
    }

    @Test
    void shouldReturnHighWhenTextContainsBothHighAndLowKeywords() {
        assertThat(service.determinePriority("A critical bug was found in a minor component"))
                .isEqualTo(Priority.HIGH);
    }

    @Test
    void shouldBeCaseInsensitive() {
        assertThat(service.determinePriority("CRITICAL bug")).isEqualTo(Priority.HIGH);
        assertThat(service.determinePriority("Minor bug")).isEqualTo(Priority.LOW);
    }
}
