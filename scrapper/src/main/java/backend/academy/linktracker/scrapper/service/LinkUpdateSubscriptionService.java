package backend.academy.linktracker.scrapper.service;

import backend.academy.linktracker.scrapper.links.ChatTrackedLink;
import backend.academy.linktracker.scrapper.links.TrackedLink;
import backend.academy.linktracker.scrapper.properties.SchedulerProperties;
import java.net.URI;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class LinkUpdateSubscriptionService {

    private final LinkService linkService;
    private final SchedulerProperties schedulerProperties;

    public Map<URI, Map<Long, TrackedLink>> findAllGroupedByUrl() {
        Map<URI, Map<Long, TrackedLink>> byUrl = new HashMap<>();
        int batchSize = schedulerProperties.getBatchSize();
        int offset = 0;
        while (true) {
            List<ChatTrackedLink> subscriptions = linkService.findSubscriptions(batchSize, offset);
            if (subscriptions.isEmpty()) {
                return byUrl;
            }
            subscriptions.forEach(
                    subscription -> byUrl.computeIfAbsent(subscription.link().url(), k -> new HashMap<>())
                            .put(subscription.chatId(), subscription.link()));
            if (subscriptions.size() < batchSize) {
                return byUrl;
            }
            offset += batchSize;
        }
    }
}
