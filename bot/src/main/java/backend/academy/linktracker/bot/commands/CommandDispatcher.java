package backend.academy.linktracker.bot.commands;

import backend.academy.linktracker.bot.metrics.BotMetrics;
import backend.academy.linktracker.bot.service.DialogueService;
import com.pengrad.telegrambot.model.Update;
import com.pengrad.telegrambot.request.SendMessage;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

@Component
@Slf4j
public class CommandDispatcher {
    private final Map<String, ChatCommand> commands;
    private final DialogueService dialogueService;
    private final BotMetrics metrics;

    public CommandDispatcher(List<ChatCommand> commandList, DialogueService dialogueService, BotMetrics metrics) {
        this.commands = commandList.stream().collect(Collectors.toMap(ChatCommand::command, Function.identity()));
        this.dialogueService = dialogueService;
        this.metrics = metrics;
    }

    public SendMessage dispatch(Update update) {
        String text = update.message().text();
        Long chatId = update.message().chat().id();

        String baseCommand = normalizeText(text);
        String metricCommand = metricCommand(baseCommand, chatId);
        String requestType = requestType(baseCommand, chatId);
        metrics.incrementCommandRequest(metricCommand, requestType);
        return metrics.timeCommand(
                "telegram_command", metricCommand, () -> dispatchMeasured(update, chatId, baseCommand));
    }

    private SendMessage dispatchMeasured(Update update, Long chatId, String baseCommand) {
        if (dialogueService.hasActiveSession(chatId)) {
            return dispatchWithinDialogue(update, chatId, baseCommand);
        }
        return dispatchCommand(update, chatId, baseCommand);
    }

    private SendMessage dispatchCommand(Update update, Long chatId, String baseCommand) {
        if (baseCommand == null) {
            return new SendMessage(chatId, "Введите /help, чтобы увидеть список команд.");
        }

        ChatCommand chatCommand = resolveCommand(baseCommand);
        if (chatCommand != null) {
            log.atInfo()
                    .setMessage("Command dispatched successfully")
                    .addKeyValue("command", baseCommand)
                    .addKeyValue("handler_class", chatCommand.getClass().getSimpleName())
                    .log();
            return chatCommand.handle(update);
        } else {
            log.atWarn()
                    .setMessage("Unknown command received")
                    .addKeyValue("command", baseCommand)
                    .log();
            return new SendMessage(chatId, "Неизвестная команда. Введите /help для получения списка доступных команд.");
        }
    }

    private SendMessage dispatchWithinDialogue(Update update, Long chatId, String text) {
        if ("/cancel".equals(text)) {
            return commands.get("/cancel").handle(update);
        }
        if (text != null && text.startsWith("/")) {
            dialogueService.cancel(chatId);
            return dispatchCommand(update, chatId, text);
        }
        String response = dialogueService.handle(chatId, text);
        return new SendMessage(chatId, response);
    }

    private ChatCommand resolveCommand(String text) {
        String commandName = text.split("\\s+", 2)[0];
        return commands.get(commandName);
    }

    private String metricCommand(String text, Long chatId) {
        if (dialogueService.hasActiveSession(chatId) && (text == null || !text.startsWith("/"))) {
            return "dialogue";
        }
        if (text == null) {
            return "plain_text";
        }
        String commandName = text.split("\\s+", 2)[0];
        return commands.containsKey(commandName) ? commandName : "unknown";
    }

    private String requestType(String text, Long chatId) {
        if (dialogueService.hasActiveSession(chatId) && (text == null || !text.startsWith("/"))) {
            return "dialogue_message";
        }
        if (text == null) {
            return "plain_message";
        }
        String commandName = text.split("\\s+", 2)[0];
        return commands.containsKey(commandName) ? "known_command" : "unknown_command";
    }

    private String normalizeText(String text) {
        return StringUtils.trimToNull(text);
    }
}
