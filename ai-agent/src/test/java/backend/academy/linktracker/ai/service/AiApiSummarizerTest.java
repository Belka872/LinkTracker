package backend.academy.linktracker.ai.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import backend.academy.linktracker.ai.configuration.AiAgentProperties;
import org.junit.jupiter.api.Test;

class AiApiSummarizerTest {

    @Test
    void shouldCallOpenAiEvenForShortTextWhenSummarizeIsExplicitlyCalled() {
        RecordingOpenAiSummaryClient client = new RecordingOpenAiSummaryClient("summary");
        AiApiSummarizer summarizer = summarizer(100, true, client);

        assertThat(summarizer.summarize("short text")).isEqualTo("summary");
        assertThat(client.calls()).isEqualTo(1);
    }

    @Test
    void shouldReturnOpenAiSummaryForLongText() {
        RecordingOpenAiSummaryClient client = new RecordingOpenAiSummaryClient(" summary from api ");
        AiApiSummarizer summarizer = summarizer(5, true, client);

        assertThat(summarizer.summarize("long text for summarization")).isEqualTo("summary from api");
        assertThat(client.calls()).isEqualTo(1);
    }

    @Test
    void shouldFallbackWhenOpenAiReturnsBlankText() {
        RecordingOpenAiSummaryClient client = new RecordingOpenAiSummaryClient(" ");
        AiApiSummarizer summarizer = summarizer(5, true, client);

        assertThat(summarizer.summarize("long text for summarization")).isEqualTo("long...");
    }

    @Test
    void shouldFallbackWhenOpenAiThrows() {
        RecordingOpenAiSummaryClient client = new RecordingOpenAiSummaryClient(new IllegalStateException("api failed"));
        AiApiSummarizer summarizer = summarizer(5, true, client);

        assertThat(summarizer.summarize("long text for summarization")).isEqualTo("long...");
    }

    @Test
    void shouldPropagateOpenAiErrorWhenFallbackDisabled() {
        RecordingOpenAiSummaryClient client = new RecordingOpenAiSummaryClient(new IllegalStateException("api failed"));
        AiApiSummarizer summarizer = summarizer(5, false, client);

        assertThatThrownBy(() -> summarizer.summarize("long text for summarization"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("api failed");
    }

    private static AiApiSummarizer summarizer(
            int threshold, boolean fallbackToStub, RecordingOpenAiSummaryClient client) {
        AiAgentProperties properties = new AiAgentProperties();
        properties.getSummarization().setThreshold(threshold);
        properties.getSummarization().setFallbackToStub(fallbackToStub);
        return new AiApiSummarizer(properties, client, new SimpleSummarizer(properties));
    }

    private static final class RecordingOpenAiSummaryClient extends OpenAiResponsesSummaryClient {
        private final String response;
        private final RuntimeException exception;
        private int calls;

        private RecordingOpenAiSummaryClient(String response) {
            super(null, new AiAgentProperties());
            this.response = response;
            this.exception = null;
        }

        private RecordingOpenAiSummaryClient(RuntimeException exception) {
            super(null, new AiAgentProperties());
            this.response = null;
            this.exception = exception;
        }

        @Override
        public String summarize(String prompt) {
            calls++;
            if (exception != null) {
                throw exception;
            }
            return response;
        }

        private int calls() {
            return calls;
        }
    }
}
