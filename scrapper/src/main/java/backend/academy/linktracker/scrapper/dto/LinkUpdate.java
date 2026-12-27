package backend.academy.linktracker.scrapper.dto;

import java.net.URI;
import java.util.List;

public record LinkUpdate(long id, URI url, String description, String author, List<Long> tgChatIds) {}
