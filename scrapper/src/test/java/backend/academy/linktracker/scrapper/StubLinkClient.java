package backend.academy.linktracker.scrapper;

import backend.academy.linktracker.scrapper.client.LinkClient;
import backend.academy.linktracker.scrapper.links.LinkCheckResult;
import backend.academy.linktracker.scrapper.links.LinkUpdateEntry;
import backend.academy.linktracker.scrapper.links.UpdateType;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

class StubLinkClient implements LinkClient {
    private final Map<URI, Instant> updates = new ConcurrentHashMap<>();
    private final Map<URI, Boolean> failures = new ConcurrentHashMap<>();

    void setLastUpdated(URI uri, Instant value) {
        updates.put(uri, value);
    }

    void setThrowOnGet(URI uri, boolean shouldThrow) {
        failures.put(uri, shouldThrow);
    }

    void reset() {
        updates.clear();
        failures.clear();
    }

    @Override
    public boolean supports(URI url) {
        return true;
    }

    @Override
    public Instant getLastUpdatedAt(URI uri) {
        if (Boolean.TRUE.equals(failures.get(uri))) {
            throw new IllegalArgumentException("External API failure");
        }
        return updates.getOrDefault(uri, Instant.parse("2024-01-01T00:00:00Z"));
    }

    @Override
    public LinkCheckResult checkForUpdates(URI url, Instant since) {
        if (Boolean.TRUE.equals(failures.get(url))) {
            throw new IllegalArgumentException("External API failure");
        }
        Instant current = updates.getOrDefault(url, Instant.parse("2024-01-01T00:00:00Z"));
        if (!current.isAfter(since)) {
            return LinkCheckResult.noUpdates();
        }
        LinkUpdateEntry entry =
                new LinkUpdateEntry(UpdateType.NEW_ISSUE, "Test update", "test-user", current, "Test preview");
        return LinkCheckResult.withUpdates(current, List.of(entry));
    }
}
