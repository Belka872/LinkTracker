package backend.academy.linktracker.bot.commands;

import com.pengrad.telegrambot.model.Update;
import com.pengrad.telegrambot.request.SendMessage;
import org.springframework.stereotype.Component;

@Component
public class HelpCommand implements ChatCommand {
    @Override
    public String command() {
        return "/help";
    }

    @Override
    public String description() {
        return "Вывести список доступных команд";
    }

    @Override
    public SendMessage handle(Update update) {
        Long chatId = update.message().chat().id();
        String helpText = """
                Доступные команды:
                /start - Запустить бота
                /help - Получить список доступных команд
                /track - Начать отслеживание ссылки
                /untrack - Перестать отслеживать ссылку
                /list [tag] - Показать отслеживаемые ссылки
                /cancel - Отменить текущий сценарий""";

        return new SendMessage(chatId, helpText);
    }
}
