package backend.academy.linktracker.bot.commands;

import backend.academy.linktracker.bot.service.DialogueService;
import com.pengrad.telegrambot.model.Update;
import com.pengrad.telegrambot.request.SendMessage;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class CancelCommand implements ChatCommand {
    private final DialogueService dialogueService;

    @Override
    public String command() {
        return "/cancel";
    }

    @Override
    public String description() {
        return "Отменить текущий сценарий";
    }

    @Override
    public SendMessage handle(Update update) {
        Long chatId = update.message().chat().id();
        String message =
                dialogueService.hasActiveSession(chatId) ? dialogueService.cancel(chatId) : "Нет активного сценария.";
        return new SendMessage(chatId, message);
    }
}
