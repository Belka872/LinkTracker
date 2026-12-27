package backend.academy.linktracker.scrapper.service;

import backend.academy.linktracker.scrapper.client.LinkClient;
import backend.academy.linktracker.scrapper.dto.LinkUpdate;
import backend.academy.linktracker.scrapper.links.LinkCheckResult;
import backend.academy.linktracker.scrapper.links.LinkUpdateEntry;
import backend.academy.linktracker.scrapper.links.TrackedLink;
import backend.academy.linktracker.scrapper.metrics.ScrapperMetrics;
import backend.academy.linktracker.scrapper.metrics.TrackedSourceClassifier;
import backend.academy.linktracker.scrapper.properties.SchedulerProperties;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Future;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.task.AsyncTaskExecutor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class LinkUpdateJob {

    private final LinkUpdateSubscriptionService linkUpdateSubscriptionService;
    private final List<LinkClient> linkClients;
    private final NotificationSender notificationSender;
    private final LinkUpdateCommitService linkUpdateCommitService;
    private final LinkMessageFormatter formatter;
    private final SchedulerProperties schedulerProperties;
    private final AsyncTaskExecutor executor;
    private final ScrapperMetrics metrics;

    @Scheduled(fixedDelayString = "${app.link-check-delay-ms:60000}")
    public void run() {
        Map<URI, Map<Long, TrackedLink>> byUrl = linkUpdateSubscriptionService.findAllGroupedByUrl();

        if (byUrl.isEmpty()) {
            return;
        }

        List<Map.Entry<URI, Map<Long, TrackedLink>>> entries = new ArrayList<>(byUrl.entrySet());
        int threadCount = Math.min(schedulerProperties.getThreadCount(), entries.size());
        int chunkSize = (entries.size() + threadCount - 1) / threadCount;

        List<Future<?>> futures = new ArrayList<>();
        for (int i = 0; i < entries.size(); i += chunkSize) {
            List<Map.Entry<URI, Map<Long, TrackedLink>>> chunk =
                    entries.subList(i, Math.min(i + chunkSize, entries.size()));
            futures.add(executor.submit(() -> processChunk(chunk)));
        }

        for (Future<?> future : futures) {
            try {
                future.get();
            } catch (Exception e) {
                log.warn("Chunk processing failed unexpectedly", e);
            }
        }
    }

    private void processChunk(List<Map.Entry<URI, Map<Long, TrackedLink>>> chunk) {
        for (Map.Entry<URI, Map<Long, TrackedLink>> entry : chunk) {
            processLink(entry.getKey(), entry.getValue());
        }
    }

    private void processLink(URI url, Map<Long, TrackedLink> chatLinks) {
        LinkClient client =
                linkClients.stream().filter(c -> c.supports(url)).findFirst().orElse(null);

        if (client == null) {
            log.warn("No client supports link, skipping: {}", url);
            return;
        }

        try {
            TrackedLink sample = chatLinks.values().iterator().next();
            LinkCheckResult result = metrics.timeRequest(
                    "external_source",
                    TrackedSourceClassifier.classify(url),
                    () -> client.checkForUpdates(url, sample.lastUpdatedAt()));

            if (!result.hasUpdates()) {
                return;
            }

            List<Long> chatIds = new ArrayList<>(chatLinks.keySet());

            List<LinkUpdate> updates = new ArrayList<>();
            for (LinkUpdateEntry updateEntry : result.entries()) {
                String description = formatter.format(url, updateEntry);
                updates.add(new LinkUpdate(sample.id(), url, description, updateEntry.author(), chatIds));
            }

            linkUpdateCommitService.commitLinkUpdates(chatLinks, result.newLastUpdatedAt(), updates);

            log.info("Recorded {} update(s) for link {} to {} chat(s)", updates.size(), url, chatIds.size());
        } catch (Exception e) {
            log.warn("Failed to process link {}", url, e);
            notifyProcessingFailure(url, chatLinks, e);
        }
    }

    private void notifyProcessingFailure(URI url, Map<Long, TrackedLink> chatLinks, Exception exception) {
        List<Long> chatIds = new ArrayList<>(chatLinks.keySet());
        if (chatIds.isEmpty()) {
            return;
        }

        TrackedLink sample = chatLinks.values().iterator().next();
        LinkUpdate failureUpdate =
                new LinkUpdate(sample.id(), url, formatter.formatProcessingFailure(url, exception), null, chatIds);

        try {
            notificationSender.sendLinkUpdate(failureUpdate);
        } catch (Exception notificationException) {
            log.warn(
                    "Failed to notify chats {} about processing error for link {}",
                    chatIds,
                    url,
                    notificationException);
        }
    }
}
