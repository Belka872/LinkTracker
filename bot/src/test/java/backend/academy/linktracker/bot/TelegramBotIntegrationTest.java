package backend.academy.linktracker.bot;

import static org.assertj.core.api.Assertions.assertThat;

import backend.academy.linktracker.bot.commands.CommandDispatcher;
import backend.academy.linktracker.bot.listener.TelegramUpdate;
import backend.academy.linktracker.bot.metrics.BotMetrics;
import com.pengrad.telegrambot.TelegramBot;
import com.pengrad.telegrambot.request.BaseRequest;
import com.pengrad.telegrambot.request.SendMessage;
import com.pengrad.telegrambot.response.BaseResponse;
import com.pengrad.telegrambot.response.SendResponse;
import com.pengrad.telegrambot.utility.BotUtils;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class TelegramBotIntegrationTest {

    @Test
    void shouldProcessUpdateAndSendReply() {
        RecordingTelegramBot telegramBot = new RecordingTelegramBot(true, 200);
        StubDispatcher dispatcher = new StubDispatcher(new SendMessage(123L, "reply"));
        TelegramUpdate telegramUpdate = new TelegramUpdate(telegramBot, dispatcher);

        int result = telegramUpdate.process(List.of(update("/start")));

        assertThat(result).isEqualTo(com.pengrad.telegrambot.UpdatesListener.CONFIRMED_UPDATES_ALL);
        assertThat(dispatcher.calls).isEqualTo(1);
        assertThat(telegramBot.sentMessages).hasSize(1);
    }

    @Test
    void shouldIgnoreInvalidUpdate() {
        RecordingTelegramBot telegramBot = new RecordingTelegramBot(true, 200);
        StubDispatcher dispatcher = new StubDispatcher(new SendMessage(123L, "reply"));
        TelegramUpdate telegramUpdate = new TelegramUpdate(telegramBot, dispatcher);

        int result = telegramUpdate.process(List.of(BotUtils.parseUpdate("{\"update_id\":1}")));

        assertThat(result).isEqualTo(com.pengrad.telegrambot.UpdatesListener.CONFIRMED_UPDATES_ALL);
        assertThat(dispatcher.calls).isZero();
        assertThat(telegramBot.sentMessages).isEmpty();
    }

    @Test
    void shouldStopProcessingOnTelegramRetryableError() {
        RecordingTelegramBot telegramBot = new RecordingTelegramBot(false, 500);
        StubDispatcher dispatcher = new StubDispatcher(new SendMessage(123L, "reply"));
        TelegramUpdate telegramUpdate = new TelegramUpdate(telegramBot, dispatcher);

        int result = telegramUpdate.process(List.of(update("/start")));

        assertThat(result).isEqualTo(com.pengrad.telegrambot.UpdatesListener.CONFIRMED_UPDATES_NONE);
    }

    @Test
    void shouldStopProcessingOnDispatcherException() {
        RecordingTelegramBot telegramBot = new RecordingTelegramBot(true, 200);
        ThrowingDispatcher dispatcher = new ThrowingDispatcher();
        TelegramUpdate telegramUpdate = new TelegramUpdate(telegramBot, dispatcher);

        int result = telegramUpdate.process(List.of(update("/start")));

        assertThat(result).isEqualTo(com.pengrad.telegrambot.UpdatesListener.CONFIRMED_UPDATES_NONE);
    }

    private static com.pengrad.telegrambot.model.Update update(String text) {
        return BotUtils.parseUpdate("""
                {
                  "update_id": 1,
                  "message": {
                    "message_id": 1,
                    "chat": { "id": 123, "type": "private" },
                    "date": 1234567890,
                    "text": "%s"
                  }
                }
                """.formatted(text));
    }

    private static final class RecordingTelegramBot extends TelegramBot {
        private final SendResponse response;
        private final List<SendMessage> sentMessages = new ArrayList<>();

        private RecordingTelegramBot(boolean ok, int code) {
            super("test-token");
            this.response = BotUtils.fromJson(
                    "{\"ok\":%s,\"error_code\":%d,\"description\":\"status\"}".formatted(ok, code), SendResponse.class);
        }

        @Override
        public <T extends BaseRequest<T, R>, R extends BaseResponse> R execute(BaseRequest<T, R> request) {
            if (request instanceof SendMessage sendMessage) {
                sentMessages.add(sendMessage);
            }
            return (R) response;
        }
    }

    private static class StubDispatcher extends CommandDispatcher {
        private final SendMessage response;
        private int calls;

        private StubDispatcher(SendMessage response) {
            super(List.of(), null, new BotMetrics(new SimpleMeterRegistry()));
            this.response = response;
        }

        @Override
        public SendMessage dispatch(com.pengrad.telegrambot.model.Update update) {
            calls++;
            return response;
        }
    }

    private static final class ThrowingDispatcher extends CommandDispatcher {
        private ThrowingDispatcher() {
            super(List.of(), null, new BotMetrics(new SimpleMeterRegistry()));
        }

        @Override
        public SendMessage dispatch(com.pengrad.telegrambot.model.Update update) {
            throw new IllegalArgumentException("boom");
        }
    }
}
