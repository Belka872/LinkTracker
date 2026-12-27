package backend.academy.linktracker.scrapper.links;

import java.time.Instant;

public record LinkUpdateEntry(UpdateType type, String title, String author, Instant createdAt, String preview) {}
