package backend.academy.linktracker.scrapper.links;

import java.net.URI;
import java.time.Instant;
import java.util.List;

public record NewTrackedLink(URI url, List<String> tags, List<String> filters, Instant lastUpdatedAt) {}
