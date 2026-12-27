package backend.academy.linktracker.ai.service;

import backend.academy.linktracker.ai.configuration.AiAgentProperties;
import com.openai.client.OpenAIClient;
import com.openai.models.responses.Response;
import com.openai.models.responses.ResponseCreateParams;
import com.openai.models.responses.ResponseOutputText;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@ConditionalOnProperty(
        prefix = "app.ai-agent.summarization",
        name = "mode",
        havingValue = "openai",
        matchIfMissing = true)
public class OpenAiResponsesSummaryClient {

    private static final int TOKENS_PER_WORD_APPROXIMATION = 3;

    private final OpenAIClient openAIClient;
    private final AiAgentProperties properties;

    public String summarize(String prompt) {
        ResponseCreateParams params = ResponseCreateParams.builder()
                .input(prompt)
                .model(properties.getOpenai().getModel())
                .maxOutputTokens((long) properties.getOpenai().getMaxOutputWords() * TOKENS_PER_WORD_APPROXIMATION)
                .build();
        Response response = openAIClient.responses().create(params);
        return response.output().stream()
                .flatMap(item -> item.message().stream())
                .flatMap(message -> message.content().stream())
                .flatMap(content -> content.outputText().stream())
                .map(ResponseOutputText::text)
                .collect(Collectors.joining());
    }
}
