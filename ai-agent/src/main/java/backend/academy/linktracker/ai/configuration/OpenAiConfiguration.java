package backend.academy.linktracker.ai.configuration;

import com.openai.client.OpenAIClient;
import com.openai.client.okhttp.OpenAIOkHttpClient;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;

@Configuration
@ConditionalOnProperty(
        prefix = "app.ai-agent.summarization",
        name = "mode",
        havingValue = "openai",
        matchIfMissing = true)
public class OpenAiConfiguration {

    @Bean
    OpenAIClient openAIClient(AiAgentProperties properties) {
        var openAiProperties = properties.getOpenai();
        String apiKey = openAiProperties.getApiKey();
        if (!StringUtils.hasText(apiKey)) {
            throw new IllegalStateException(
                    "OPENAI_API_KEY or YANDEX_API_KEY must be set when app.ai-agent.summarization.mode=openai");
        }
        var builder = OpenAIOkHttpClient.builder().apiKey(apiKey).timeout(openAiProperties.getTimeout());

        if (StringUtils.hasText(openAiProperties.getBaseUrl())) {
            builder.baseUrl(openAiProperties.getBaseUrl());
        }
        if (StringUtils.hasText(openAiProperties.getProject())) {
            builder.project(openAiProperties.getProject());
        }

        return builder.build();
    }
}
