package backend.academy.linktracker.ai.configuration;

import backend.academy.linktracker.ai.service.AiApiSummarizer;
import backend.academy.linktracker.ai.service.OpenAiResponsesSummaryClient;
import backend.academy.linktracker.ai.service.SimpleSummarizer;
import backend.academy.linktracker.ai.service.Summarizer;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

@Configuration
public class SummarizerConfiguration {

    @Bean
    SimpleSummarizer simpleSummarizer(AiAgentProperties properties) {
        return new SimpleSummarizer(properties);
    }

    @Bean
    @Primary
    @ConditionalOnProperty(
            prefix = "app.ai-agent.summarization",
            name = "mode",
            havingValue = "openai",
            matchIfMissing = true)
    Summarizer aiApiSummarizer(
            AiAgentProperties properties,
            OpenAiResponsesSummaryClient openAiSummaryClient,
            SimpleSummarizer simpleSummarizer) {
        return new AiApiSummarizer(properties, openAiSummaryClient, simpleSummarizer);
    }
}
