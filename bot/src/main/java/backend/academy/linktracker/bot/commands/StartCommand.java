package backend.academy.linktracker.bot.commands;

import backend.academy.linktracker.bot.client.ScrapperClient;
import com.pengrad.telegrambot.model.Update;
import com.pengrad.telegrambot.request.SendMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;

@Slf4j
@Component
@RequiredArgsConstructor
public class StartCommand implements ChatCommand {
    private static final String SCRAPPER_UNAVAILABLE = "Клиент сейчас недоступен.";

    private final ScrapperClient scrapperClient;

    @Override
    public String command() {
        return "/start";
    }

    @Override
    public String description() {
        return "Начать работу с ботом";
    }

    @Override
    public SendMessage handle(Update update) {
        Long chatId = update.message().chat().id();
        try {
            scrapperClient.registerChat(chatId);
        } catch (HttpClientErrorException.Conflict ignored) {
            log.debug("Чат {} уже зарегистрирован", chatId);
        } catch (Exception exception) {
            log.error("Scrapper недоступен при вызове /start для чата {}", chatId, exception);
            return new SendMessage(chatId, SCRAPPER_UNAVAILABLE);
        }
        return new SendMessage(
                chatId, "Привет! Я бот для отслеживания ссылок. Используй /help, чтобы узнать о доступных командах.");
    }
}
