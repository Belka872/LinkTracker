package backend.academy.linktracker.bot.listener;

import backend.academy.linktracker.bot.commands.CommandDispatcher;
import com.pengrad.telegrambot.TelegramBot;
import com.pengrad.telegrambot.UpdatesListener;
import com.pengrad.telegrambot.model.Update;
import com.pengrad.telegrambot.model.User;
import com.pengrad.telegrambot.request.SendMessage;
import com.pengrad.telegrambot.response.SendResponse;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Component
@Slf4j
@RequiredArgsConstructor
public class TelegramUpdate {
    private final TelegramBot telegramBot;
    private final CommandDispatcher telegramDispatcher;

    public int process(List<Update> updates) {
        int lastProcessedId = UpdatesListener.CONFIRMED_UPDATES_NONE;

        for (Update update : updates) {
            if (isValidMessage(update)) {
                boolean shouldContinue = processUpdate(update);
                if (!shouldContinue) {
                    return lastProcessedId;
                }
            }
            lastProcessedId = update.updateId();
        }
        return UpdatesListener.CONFIRMED_UPDATES_ALL;
    }

    boolean isValidMessage(Update update) {
        var message = update.message();
        return message != null && message.text() != null && message.chat() != null;
    }

    boolean processUpdate(Update update) {
        var message = update.message();
        Long chatId = message.chat().id();
        String command = message.text();
        String username =
                Optional.ofNullable(message.from()).map(User::username).orElse("unknown");
        try {
            SendResponse sendResponse = createResponse(update);
            if (!sendResponse.isOk()) {
                logTelegramError(chatId, sendResponse);
                int errorCode = sendResponse.errorCode();
                if (errorCode == 429 || errorCode >= 500) {
                    return false;
                }
            } else {
                logTelegramRecive(chatId, username, command);
                return true;
            }
        } catch (Exception e) {
            logTelegramUpdateError(chatId, update.updateId(), e);
            return false;
        }
        return false;
    }

    private SendResponse createResponse(Update update) {
        SendMessage sendMessage = telegramDispatcher.dispatch(update);
        return telegramBot.execute(sendMessage);
    }

    private void logTelegramError(Long chatId, SendResponse sendResponse) {
        log.atError()
                .setMessage("Failed to send response message to Telegram")
                .addKeyValue("chat_id", chatId)
                .addKeyValue("error_code", sendResponse.errorCode())
                .addKeyValue("description", sendResponse.description())
                .log();
    }

    private void logTelegramRecive(Long chatId, String username, String command) {
        log.atInfo()
                .setMessage("Received incoming message")
                .addKeyValue("chat_id", chatId)
                .addKeyValue("username", username)
                .addKeyValue("text_length", command.length())
                .log();
    }

    private void logTelegramUpdateError(Long chatId, Integer updateId, Exception e) {
        log.atError()
                .setMessage("Failed to process telegram update")
                .addKeyValue("chat_id", chatId)
                .addKeyValue("update_id", updateId)
                .setCause(e)
                .log();
    }
}
