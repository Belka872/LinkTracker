package backend.academy.linktracker.scrapper.repository.table.model;

import java.net.URI;
import java.time.Instant;

public record LinkRow(long id, URI url, Instant lastUpdatedAt) {}
