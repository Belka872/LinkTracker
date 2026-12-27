package backend.academy.linktracker.bot.service;

import java.net.URI;
import java.util.List;

public record UserSession(SessionState state, URI link, List<String> tags, List<String> filters) {}
