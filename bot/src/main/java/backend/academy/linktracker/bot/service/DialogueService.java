package backend.academy.linktracker.bot.service;

import backend.academy.linktracker.bot.client.ScrapperClient;
import java.net.URI;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;

@Service
@RequiredArgsConstructor
@Slf4j
public class DialogueService {
    private static final String TRACK_STARTED = "Отправьте ссылку, которую нужно отслеживать.";
    private static final String UNTRACK_STARTED = "Отправьте ссылку, которую нужно перестать отслеживать.";
    private static final String ASK_TAGS = "Теперь отправьте теги через запятую или `-`, если теги не нужны.";
    private static final String CANCELLED = "Текущий сценарий отменен.";
    private static final String INVALID_LINK = "Некорректная ссылка";
    private static final String LINK_ALREADY_TRACKED = "Ссылка уже отслеживается";
    private static final String LINK_NOT_TRACKED = "Такая ссылка не отслеживается.";
    private static final String LINK_UNAVAILABLE = "Ссылка не найдена или недоступна.";
    private static final String SCRAPPER_UNAVAILABLE = "Клиент сейчас недоступен.";

    private final ScrapperClient scrapperClient;
    private final SupportedLinkValidator supportedLinkValidator;
    private final Map<Long, UserSession> sessions = new ConcurrentHashMap<>();

    public String startTrack(long chatId) {
        try {
            ensureChatRegistered(chatId);
        } catch (Exception exception) {
            return SCRAPPER_UNAVAILABLE;
        }
        sessions.put(chatId, new UserSession(SessionState.TRACK_AWAIT_LINK, null, List.of(), List.of()));
        return TRACK_STARTED;
    }

    public String startUntrack(long chatId) {
        sessions.put(chatId, new UserSession(SessionState.UNTRACK_AWAIT_LINK, null, List.of(), List.of()));
        return UNTRACK_STARTED;
    }

    public boolean hasActiveSession(long chatId) {
        return sessions.containsKey(chatId);
    }

    public String cancel(long chatId) {
        sessions.remove(chatId);
        return CANCELLED;
    }

    public String handle(long chatId, String text) {
        UserSession session = sessions.get(chatId);
        if (session == null) {
            return null;
        }
        return switch (session.state()) {
            case TRACK_AWAIT_LINK -> handleTrackLink(chatId, text);
            case TRACK_AWAIT_TAGS -> handleTrackTags(chatId, text, session);
            case UNTRACK_AWAIT_LINK -> handleUntrackLink(chatId, text);
        };
    }

    private String handleTrackLink(long chatId, String text) {
        URI uri = parseUri(text);
        if (uri == null) {
            return INVALID_LINK;
        }
        sessions.put(chatId, new UserSession(SessionState.TRACK_AWAIT_TAGS, uri, List.of(), List.of()));
        return ASK_TAGS;
    }

    private String handleTrackTags(long chatId, String text, UserSession session) {
        List<String> tags = parseTags(text);
        try {
            addTrackedLink(chatId, session.link(), tags);
            log.atInfo()
                    .setMessage("Link tracking created")
                    .addKeyValue("chat_id", chatId)
                    .addKeyValue("link", session.link())
                    .addKeyValue("tags", tags)
                    .log();
            return "Ссылка добавлена в отслеживание.";
        } catch (HttpClientErrorException.Conflict exception) {
            sessions.remove(chatId);
            return LINK_ALREADY_TRACKED;
        } catch (HttpClientErrorException.BadRequest exception) {
            sessions.remove(chatId);
            return INVALID_LINK;
        } catch (HttpServerErrorException exception) {
            sessions.remove(chatId);
            log.atWarn()
                    .setMessage("Scrapper returned server error when adding link")
                    .addKeyValue("chat_id", chatId)
                    .addKeyValue("link", session.link())
                    .setCause(exception)
                    .log();
            return LINK_UNAVAILABLE;
        } catch (Exception exception) {
            sessions.remove(chatId);
            log.error("Scrapper недоступен при добавлении ссылки для чата {}", chatId, exception);
            return SCRAPPER_UNAVAILABLE;
        }
    }

    private String handleUntrackLink(long chatId, String text) {
        URI uri = parseUri(text);
        if (uri == null) {
            return INVALID_LINK;
        }
        try {
            removeTrackedLink(chatId, uri);
            log.atInfo()
                    .setMessage("Link tracking removed")
                    .addKeyValue("chat_id", chatId)
                    .addKeyValue("link", uri)
                    .log();
            return "Ссылка удалена из отслеживания.";
        } catch (HttpClientErrorException.NotFound exception) {
            sessions.remove(chatId);
            return LINK_NOT_TRACKED;
        } catch (HttpClientErrorException.BadRequest exception) {
            sessions.remove(chatId);
            return INVALID_LINK;
        } catch (Exception exception) {
            sessions.remove(chatId);
            log.error("Scrapper недоступен при удалении ссылки для чата {}", chatId, exception);
            return SCRAPPER_UNAVAILABLE;
        }
    }

    private URI parseUri(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            URI uri = URI.create(text.trim());
            String scheme = uri.getScheme();
            String host = uri.getHost();
            if (scheme == null || host == null) {
                return null;
            }
            if (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme)) {
                return null;
            }
            if (!supportedLinkValidator.supports(uri)) {
                return null;
            }
            return uri;
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    private List<String> parseTags(String text) {
        return parseCommaSeparatedValues(text);
    }

    private List<String> parseCommaSeparatedValues(String text) {
        if (text == null || text.isBlank() || "-".equals(text.trim())) {
            return List.of();
        }
        return Arrays.stream(text.split(","))
                .map(String::trim)
                .filter(tag -> !tag.isBlank())
                .distinct()
                .toList();
    }

    private void addTrackedLink(long chatId, URI link, List<String> tags) {
        ensureChatRegistered(chatId);
        scrapperClient.addLink(chatId, link, tags, List.of());
        sessions.remove(chatId);
    }

    private void removeTrackedLink(long chatId, URI uri) {
        ensureChatRegistered(chatId);
        scrapperClient.removeLink(chatId, uri);
        sessions.remove(chatId);
    }

    private void ensureChatRegistered(long chatId) {
        try {
            scrapperClient.registerChat(chatId);
        } catch (HttpClientErrorException.Conflict exception) {
            log.atDebug()
                    .setMessage("Chat already registered")
                    .addKeyValue("chat_id", chatId)
                    .log();
        } catch (Exception exception) {
            log.error("Scrapper недоступен при регистрации чата {}", chatId, exception);
            throw exception;
        }
    }
}
