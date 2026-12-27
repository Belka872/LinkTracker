package backend.academy.linktracker.scrapper.links;

import java.time.Instant;
import java.util.List;

public record LinkCheckResult(boolean hasUpdates, Instant newLastUpdatedAt, List<LinkUpdateEntry> entries) {

    public static LinkCheckResult noUpdates() {
        return new LinkCheckResult(false, null, List.of());
    }

    public static LinkCheckResult withUpdates(Instant newLastUpdatedAt, List<LinkUpdateEntry> entries) {
        return new LinkCheckResult(true, newLastUpdatedAt, entries);
    }
}
