package backend.academy.linktracker.ai.service;

import backend.academy.linktracker.ai.configuration.AiAgentProperties;
import backend.academy.linktracker.ai.dto.Priority;
import io.micrometer.common.util.StringUtils;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class UpdatePrioritizationService {

    private final AiAgentProperties properties;

    public Priority determinePriority(String text) {
        if (StringUtils.isBlank(text)) {
            return Priority.MEDIUM;
        }

        String lowerText = text.toLowerCase(Locale.ROOT);

        List<String> highKeywords = properties.getPrioritization().getHighKeywords();
        if (highKeywords != null) {
            for (String keyword : highKeywords) {
                if (keyword != null && !keyword.isBlank() && lowerText.contains(keyword.toLowerCase(Locale.ROOT))) {
                    return Priority.HIGH;
                }
            }
        }

        List<String> lowKeywords = properties.getPrioritization().getLowKeywords();
        if (lowKeywords != null) {
            for (String keyword : lowKeywords) {
                if (keyword != null && !keyword.isBlank() && lowerText.contains(keyword.toLowerCase(Locale.ROOT))) {
                    return Priority.LOW;
                }
            }
        }

        return Priority.MEDIUM;
    }
}
