package backend.academy.linktracker.ai.service;

import backend.academy.linktracker.ai.configuration.AiAgentProperties;
import backend.academy.linktracker.ai.dto.LinkUpdate;
import backend.academy.linktracker.ai.dto.Priority;
import backend.academy.linktracker.ai.dto.ProcessedLinkUpdate;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class LinkUpdateProcessingService {

    private final UpdateFilterService updateFilterService;
    private final Summarizer summarizer;
    private final AiAgentProperties properties;
    private final UpdatePrioritizationService prioritizationService;

    public Optional<ProcessedLinkUpdate> process(LinkUpdate update) {
        if (!updateFilterService.shouldProcess(update)) {
            return Optional.empty();
        }

        String description = update.description();
        if (description.length() > properties.getSummarization().getThreshold()) {
            description = summarizer.summarize(description);
        }
        Priority priority = prioritizationService.determinePriority(description);
        return Optional.of(
                new ProcessedLinkUpdate(update.id(), update.url(), description, update.tgChatIds(), priority));
    }
}
