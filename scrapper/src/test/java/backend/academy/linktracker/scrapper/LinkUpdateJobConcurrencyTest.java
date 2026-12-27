package backend.academy.linktracker.scrapper;

import static org.assertj.core.api.Assertions.assertThat;

import backend.academy.linktracker.scrapper.client.LinkClient;
import backend.academy.linktracker.scrapper.dto.LinkUpdate;
import backend.academy.linktracker.scrapper.links.LinkCheckResult;
import backend.academy.linktracker.scrapper.links.LinkUpdateEntry;
import backend.academy.linktracker.scrapper.links.NewTrackedLink;
import backend.academy.linktracker.scrapper.links.TrackedLink;
import backend.academy.linktracker.scrapper.links.UpdateType;
import backend.academy.linktracker.scrapper.metrics.ScrapperMetrics;
import backend.academy.linktracker.scrapper.properties.SchedulerProperties;
import backend.academy.linktracker.scrapper.service.LinkMessageFormatter;
import backend.academy.linktracker.scrapper.service.LinkService;
import backend.academy.linktracker.scrapper.service.LinkUpdateCommitService;
import backend.academy.linktracker.scrapper.service.LinkUpdateJob;
import backend.academy.linktracker.scrapper.service.LinkUpdateSubscriptionService;
import backend.academy.linktracker.scrapper.service.NotificationSender;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.net.URI;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.core.task.AsyncTaskExecutor;
import org.springframework.scheduling.concurrent.ConcurrentTaskExecutor;

class LinkUpdateJobConcurrencyTest {

    private static final Instant LAST_UPDATED_AT = Instant.parse("2024-01-01T00:00:00Z");
    private static final long FIRST_CHAT_ID = 101L;
    private static final long SECOND_CHAT_ID = 202L;

    @Test
    void shouldProcessChunksConcurrently() {
        URI firstUrl = URI.create("https://github.com/octocat/repo-one");
        URI secondUrl = URI.create("https://github.com/octocat/repo-two");
        ConcurrencyAwareLinkClient client = new ConcurrencyAwareLinkClient(Set.of(firstUrl, secondUrl), 2);
        RecordingLinkService linkService = new RecordingLinkService();

        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            createJob(executor, 2, groupedLinks(firstUrl, secondUrl), client, linkService)
                    .run();
        }

        assertThat(client.maxActiveCalls()).isEqualTo(2);
        assertThat(linkService.savedChatIds()).containsExactlyInAnyOrder(FIRST_CHAT_ID, SECOND_CHAT_ID);
    }

    @Test
    void shouldProcessSequentiallyWithSingleWorker() {
        URI firstUrl = URI.create("https://github.com/octocat/repo-three");
        URI secondUrl = URI.create("https://github.com/octocat/repo-four");
        ConcurrencyAwareLinkClient client = new ConcurrencyAwareLinkClient(Set.of(firstUrl, secondUrl), 2);
        RecordingLinkService linkService = new RecordingLinkService();

        try (ExecutorService executor = Executors.newFixedThreadPool(1)) {
            createJob(executor, 1, groupedLinks(firstUrl, secondUrl), client, linkService)
                    .run();
        }

        assertThat(client.maxActiveCalls()).isEqualTo(1);
        assertThat(linkService.savedChatIds()).containsExactlyInAnyOrder(FIRST_CHAT_ID, SECOND_CHAT_ID);
    }

    private LinkUpdateJob createJob(
            ExecutorService executor,
            int threadCount,
            Map<URI, Map<Long, TrackedLink>> groupedLinks,
            LinkClient client,
            RecordingLinkService linkService) {
        SchedulerProperties schedulerProperties = new SchedulerProperties();
        schedulerProperties.setThreadCount(threadCount);
        schedulerProperties.setBatchSize(500);

        NoOpNotificationSender notificationSender = new NoOpNotificationSender();
        return new LinkUpdateJob(
                new StubLinkUpdateSubscriptionService(groupedLinks),
                List.of(client),
                notificationSender,
                new LinkUpdateCommitService(linkService, notificationSender),
                new LinkMessageFormatter(),
                schedulerProperties,
                taskExecutor(executor),
                new ScrapperMetrics(new SimpleMeterRegistry()));
    }

    private AsyncTaskExecutor taskExecutor(ExecutorService executor) {
        return new ConcurrentTaskExecutor(executor);
    }

    private Map<URI, Map<Long, TrackedLink>> groupedLinks(URI firstUrl, URI secondUrl) {
        Map<URI, Map<Long, TrackedLink>> groupedLinks = new LinkedHashMap<>();
        groupedLinks.put(firstUrl, Map.of(FIRST_CHAT_ID, trackedLink(1L, firstUrl)));
        groupedLinks.put(secondUrl, Map.of(SECOND_CHAT_ID, trackedLink(2L, secondUrl)));
        return groupedLinks;
    }

    private TrackedLink trackedLink(long id, URI url) {
        return new TrackedLink(id, url, List.of("work"), List.of("type=repo"), LAST_UPDATED_AT);
    }

    private static final class ConcurrencyAwareLinkClient implements LinkClient {
        private static final long WAIT_FOR_PARALLEL_START_MS = 500;
        private static final long PROCESSING_DELAY_MS = 50;

        private final Set<URI> supportedUrls;
        private final CountDownLatch startedLatch;
        private final AtomicInteger activeCalls = new AtomicInteger();
        private final AtomicInteger maxActiveCalls = new AtomicInteger();

        private ConcurrencyAwareLinkClient(Set<URI> supportedUrls, int expectedStarts) {
            this.supportedUrls = supportedUrls;
            this.startedLatch = new CountDownLatch(expectedStarts);
        }

        @Override
        public boolean supports(URI url) {
            return supportedUrls.contains(url);
        }

        @Override
        public Instant getLastUpdatedAt(URI url) {
            return LAST_UPDATED_AT;
        }

        @Override
        public LinkCheckResult checkForUpdates(URI url, Instant since) {
            int currentActiveCalls = activeCalls.incrementAndGet();
            maxActiveCalls.accumulateAndGet(currentActiveCalls, Math::max);
            startedLatch.countDown();

            try {
                startedLatch.await(WAIT_FOR_PARALLEL_START_MS, TimeUnit.MILLISECONDS);
                Thread.sleep(PROCESSING_DELAY_MS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Interrupted while simulating concurrent check", e);
            } finally {
                activeCalls.decrementAndGet();
            }

            Instant createdAt = since.plusSeconds(1);
            LinkUpdateEntry entry =
                    new LinkUpdateEntry(UpdateType.NEW_ISSUE, "Concurrent update", "test-user", createdAt, "Preview");
            return LinkCheckResult.withUpdates(since.plusSeconds(2), List.of(entry));
        }

        private int maxActiveCalls() {
            return maxActiveCalls.get();
        }
    }

    private static final class RecordingLinkService extends LinkService {
        private final List<Long> savedChatIds = new CopyOnWriteArrayList<>();

        private RecordingLinkService() {
            super(null, null, null, null, null);
        }

        @Override
        public TrackedLink save(long chatId, NewTrackedLink link) {
            savedChatIds.add(chatId);
            return new TrackedLink(chatId, link.url(), link.tags(), link.filters(), link.lastUpdatedAt());
        }

        private List<Long> savedChatIds() {
            return List.copyOf(savedChatIds);
        }
    }

    private static final class StubLinkUpdateSubscriptionService extends LinkUpdateSubscriptionService {
        private final Map<URI, Map<Long, TrackedLink>> groupedLinks;

        private StubLinkUpdateSubscriptionService(Map<URI, Map<Long, TrackedLink>> groupedLinks) {
            super(null, null);
            this.groupedLinks = groupedLinks;
        }

        @Override
        public Map<URI, Map<Long, TrackedLink>> findAllGroupedByUrl() {
            return groupedLinks;
        }
    }

    private static final class NoOpNotificationSender implements NotificationSender {
        @Override
        public void sendLinkUpdate(LinkUpdate update) {
            // no-op
        }
    }
}
