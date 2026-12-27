package backend.academy.linktracker.scrapper.client;

import backend.academy.linktracker.scrapper.links.LinkCheckResult;
import java.net.URI;
import java.time.Instant;

public interface LinkClient {

    boolean supports(URI url);

    Instant getLastUpdatedAt(URI url);

    LinkCheckResult checkForUpdates(URI url, Instant since);
}
