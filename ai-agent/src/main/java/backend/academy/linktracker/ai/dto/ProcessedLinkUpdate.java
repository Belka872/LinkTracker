package backend.academy.linktracker.ai.dto;

import java.util.List;

public record ProcessedLinkUpdate(long id, String url, String description, List<Long> tgChatIds, Priority priority) {}
