package backend.academy.linktracker.ai.service;

import backend.academy.linktracker.ai.configuration.AiAgentProperties;
import backend.academy.linktracker.ai.dto.LinkUpdate;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class UpdateFilterService {

    private final AiAgentProperties properties;

    public boolean shouldProcess(LinkUpdate update) {
        String description = update.description();
        if (!StringUtils.hasText(description)) {
            return false;
        }
        if (description.length() < properties.getFiltering().getMinLength()) {
            return false;
        }
        if (isExcludedAuthor(update.author())) {
            return false;
        }
        return !containsStopWord(description);
    }

    private boolean isExcludedAuthor(String author) {
        if (!StringUtils.hasText(author)) {
            return false;
        }
        String normalizedAuthor = normalize(author);
        return normalized(properties.getFiltering().getExcludedAuthors()).stream()
                .anyMatch(normalizedAuthor::equals);
    }

    private boolean containsStopWord(String description) {
        String normalizedDescription = normalize(description);
        Set<String> stopWords =
                new HashSet<>(normalized(properties.getFiltering().getStopWords()));
        return Arrays.stream(normalizedDescription.split("(?U)\\W+")).anyMatch(stopWords::contains);
    }

    private static List<String> normalized(List<String> values) {
        if (values == null) {
            return List.of();
        }
        return values.stream()
                .filter(StringUtils::hasText)
                .map(UpdateFilterService::normalize)
                .toList();
    }

    private static String normalize(String value) {
        return value.toLowerCase(Locale.ROOT);
    }
}
