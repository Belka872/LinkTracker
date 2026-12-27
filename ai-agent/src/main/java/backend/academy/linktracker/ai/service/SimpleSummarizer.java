package backend.academy.linktracker.ai.service;

import backend.academy.linktracker.ai.configuration.AiAgentProperties;
import java.util.Objects;

public class SimpleSummarizer implements Summarizer {

    private final AiAgentProperties properties;

    public SimpleSummarizer(AiAgentProperties properties) {
        this.properties = properties;
    }

    @Override
    public String summarize(String text) {
        Objects.requireNonNull(text, "text");
        int threshold = properties.getSummarization().getThreshold();
        return text.substring(0, threshold).stripTrailing() + "...";
    }
}
