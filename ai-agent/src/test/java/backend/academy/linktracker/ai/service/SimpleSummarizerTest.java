package backend.academy.linktracker.ai.service;

import static org.assertj.core.api.Assertions.assertThat;

import backend.academy.linktracker.ai.configuration.AiAgentProperties;
import org.junit.jupiter.api.Test;

class SimpleSummarizerTest {

    @Test
    void shouldCutLongTextAndAddEllipsis() {
        SimpleSummarizer summarizer = summarizer(10);

        assertThat(summarizer.summarize("0123456789abcdef")).isEqualTo("0123456789...");
    }

    @Test
    void shouldHandleZeroThreshold() {
        SimpleSummarizer summarizer = summarizer(0);

        assertThat(summarizer.summarize("text")).isEqualTo("...");
    }

    private static SimpleSummarizer summarizer(int threshold) {
        AiAgentProperties properties = new AiAgentProperties();
        properties.getSummarization().setThreshold(threshold);
        return new SimpleSummarizer(properties);
    }
}
