package backend.academy.linktracker.bot.listener;

import backend.academy.linktracker.bot.commands.ChatCommand;
import com.pengrad.telegrambot.TelegramBot;
import com.pengrad.telegrambot.model.BotCommand;
import com.pengrad.telegrambot.request.SetMyCommands;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(prefix = "app.telegram", name = "auto-start", havingValue = "true", matchIfMissing = true)
@RequiredArgsConstructor
public class TelegramRun implements ApplicationRunner {
    private final TelegramUpdate telegramUpdate;
    private final TelegramBot telegramBot;
    private final List<ChatCommand> commands;

    @Override
    public void run(ApplicationArguments args) throws Exception {
        telegramBot.setUpdatesListener(telegramUpdate::process);
        BotCommand[] botCommands = commands.stream()
                .map(c -> new BotCommand(c.command(), c.description()))
                .toArray(BotCommand[]::new);

        SetMyCommands setMyCommandsRequest = new SetMyCommands(botCommands);

        telegramBot.execute(setMyCommandsRequest);
    }
}
