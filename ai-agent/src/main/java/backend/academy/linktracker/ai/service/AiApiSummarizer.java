package backend.academy.linktracker.ai.service;

import backend.academy.linktracker.ai.configuration.AiAgentProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.util.StringUtils;

@RequiredArgsConstructor
@Slf4j
public class AiApiSummarizer implements Summarizer {

    private final AiAgentProperties properties;
    private final OpenAiResponsesSummaryClient openAiSummaryClient;
    private final SimpleSummarizer simpleSummarizer;

    @Override
    public String summarize(String text) {
        try {
            String summary = openAiSummaryClient.summarize(prompt(text));
            if (StringUtils.hasText(summary)) {
                return summary.strip();
            }
            return fallback(text, new IllegalStateException("OpenAI returned blank summary"));
        } catch (RuntimeException exception) {
            return fallback(text, exception);
        }
    }

    private String fallback(String text, RuntimeException exception) {
        if (!properties.getSummarization().isFallbackToStub()) {
            throw exception;
        }
        log.warn("OpenAI summarization failed, using local fallback", exception);
        return simpleSummarizer.summarize(text);
    }

    private static String prompt(String description) {
        return """
                Summarize the following link update in 2-3 short sentences.
                Update:
                """ + description;
    }
}
