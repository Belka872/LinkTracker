package backend.academy.linktracker.bot.commands;

import backend.academy.linktracker.bot.client.ScrapperClient;
import backend.academy.linktracker.bot.dto.LinkResponse;
import backend.academy.linktracker.bot.dto.ListLinksResponse;
import com.pengrad.telegrambot.model.Update;
import com.pengrad.telegrambot.request.SendMessage;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;

@Slf4j
@Component
@RequiredArgsConstructor
public class ListCommand implements ChatCommand {
    private static final String EMPTY_LIST_MESSAGE = "Список отслеживаемых ссылок пуст.";
    private static final String SCRAPPER_UNAVAILABLE = "Клиент сейчас недоступен.";

    private final ScrapperClient scrapperClient;

    @Override
    public String command() {
        return "/list";
    }

    @Override
    public String description() {
        return "Показать отслеживаемые ссылки";
    }

    @Override
    public SendMessage handle(Update update) {
        Long chatId = update.message().chat().id();
        String text = update.message().text();
        String[] parts = text.trim().split("\\s+", 3);
        String tag = parts.length > 1 ? parts[1] : null;

        ListLinksResponse response;
        try {
            response = scrapperClient.listLinks(chatId, tag);
        } catch (HttpClientErrorException.NotFound exception) {
            ensureChatRegistered(chatId);
            response = new ListLinksResponse(List.of(), 0);
        } catch (Exception exception) {
            log.error("Scrapper недоступен при вызове /list для чата {}", chatId, exception);
            return new SendMessage(chatId, SCRAPPER_UNAVAILABLE);
        }

        if (response.links().isEmpty()) {
            return new SendMessage(chatId, EMPTY_LIST_MESSAGE);
        }

        String message = response.links().stream().map(this::formatLink).collect(Collectors.joining("\n"));
        return new SendMessage(chatId, message);
    }

    private String formatLink(LinkResponse link) {
        String tags = link.tags().isEmpty() ? "" : " [теги: %s]".formatted(String.join(", ", link.tags()));
        return "- %s%s".formatted(link.url(), tags);
    }

    private void ensureChatRegistered(long chatId) {
        try {
            scrapperClient.registerChat(chatId);
        } catch (HttpClientErrorException.Conflict ignored) {
            log.debug("Чат {} уже зарегистрирован", chatId);
        }
    }
}
