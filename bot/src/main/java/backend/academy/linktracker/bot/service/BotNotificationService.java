package backend.academy.linktracker.bot.service;

import backend.academy.linktracker.bot.dto.LinkUpdate;
import backend.academy.linktracker.bot.metrics.BotMetrics;
import com.pengrad.telegrambot.TelegramBot;
import com.pengrad.telegrambot.request.SendMessage;
import com.pengrad.telegrambot.response.SendResponse;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class BotNotificationService {
    private static final int MAX_RETRY_ATTEMPTS = 5;
    private static final long RETRY_DELAY_MS = 500;

    private final TelegramBot telegramBot;
    private final BotMetrics metrics;

    public void sendLinkUpdate(LinkUpdate update) {
        for (Long chatId : update.tgChatIds()) {
            try {
                SendResponse response = sendWithRetry(chatId, update.description());
                if (!response.isOk()) {
                    String description = response.description();
                    Integer errorCode = response.errorCode();
                    throw new IllegalStateException("Telegram API rejected notification: errorCode=" + errorCode
                            + ", description=" + description);
                }
                metrics.incrementSentNotification();
                log.atInfo()
                        .setMessage("Sent link update notification")
                        .addKeyValue("chat_id", chatId)
                        .addKeyValue("link_id", update.id())
                        .addKeyValue("url", update.url())
                        .log();
            } catch (Exception e) {
                log.atWarn()
                        .setMessage("Failed to send link update notification")
                        .addKeyValue("chat_id", chatId)
                        .addKeyValue("link_id", update.id())
                        .addKeyValue("url", update.url())
                        .setCause(e)
                        .log();
                throw e;
            }
        }
    }

    private SendResponse sendWithRetry(Long chatId, String description) {
        Exception lastException = null;

        for (int attempt = 1; attempt <= MAX_RETRY_ATTEMPTS; attempt++) {
            try {
                return telegramBot.execute(new SendMessage(chatId, description));
            } catch (Exception e) {
                if (!isNetworkException(e)) {
                    throw e;
                }

                lastException = e;
                if (attempt < MAX_RETRY_ATTEMPTS) {
                    try {
                        Thread.sleep(RETRY_DELAY_MS);
                    } catch (InterruptedException interruptedException) {
                        Thread.currentThread().interrupt();
                        throw new IllegalStateException("Retry interrupted", interruptedException);
                    }
                }
            }
        }

        throw new IllegalStateException("Failed to send Telegram notification after retries", lastException);
    }

    private boolean isNetworkException(Throwable throwable) {
        Throwable current = throwable;
        while (current != null) {
            if (current instanceof IOException) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }
}
