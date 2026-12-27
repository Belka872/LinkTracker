package backend.academy.linktracker.bot.command;

import static org.assertj.core.api.Assertions.assertThat;

import backend.academy.linktracker.bot.client.ScrapperClient;
import backend.academy.linktracker.bot.client.ScrapperHttpClient;
import backend.academy.linktracker.bot.commands.CancelCommand;
import backend.academy.linktracker.bot.commands.CommandDispatcher;
import backend.academy.linktracker.bot.commands.HelpCommand;
import backend.academy.linktracker.bot.commands.ListCommand;
import backend.academy.linktracker.bot.commands.StartCommand;
import backend.academy.linktracker.bot.commands.TrackCommand;
import backend.academy.linktracker.bot.commands.UntrackCommand;
import backend.academy.linktracker.bot.dto.AddLinkRequest;
import backend.academy.linktracker.bot.dto.LinkResponse;
import backend.academy.linktracker.bot.dto.ListLinksResponse;
import backend.academy.linktracker.bot.dto.RemoveLinkRequest;
import backend.academy.linktracker.bot.metrics.BotMetrics;
import backend.academy.linktracker.bot.service.DialogueService;
import backend.academy.linktracker.bot.service.SupportedLinkValidator;
import com.pengrad.telegrambot.model.Update;
import com.pengrad.telegrambot.request.SendMessage;
import com.pengrad.telegrambot.utility.BotUtils;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.HttpClientErrorException;

class CommandDispatcherTest {

    private static final long TEST_CHAT_ID = 12345L;
    private static final String UNKNOWN_COMMAND_TEXT =
            "Неизвестная команда. Введите /help для получения списка доступных команд.";

    private FakeScrapperHttpClient scrapperHttpClient;
    private SimpleMeterRegistry meterRegistry;
    private CommandDispatcher dispatcher;

    @BeforeEach
    void setUp() {
        scrapperHttpClient = new FakeScrapperHttpClient();
        meterRegistry = new SimpleMeterRegistry();
        BotMetrics metrics = new BotMetrics(meterRegistry);
        ScrapperClient scrapperClient = new ScrapperClient(scrapperHttpClient, metrics);
        DialogueService dialogueService = new DialogueService(scrapperClient, new SupportedLinkValidator());

        dispatcher = new CommandDispatcher(
                List.of(
                        new StartCommand(scrapperClient),
                        new HelpCommand(),
                        new TrackCommand(dialogueService),
                        new UntrackCommand(dialogueService),
                        new ListCommand(scrapperClient),
                        new CancelCommand(dialogueService)),
                dialogueService,
                metrics);
    }

    @Test
    void shouldReturnGreetingOnStartCommand() {
        SendMessage response = dispatch("/start");

        assertThat(response).isNotNull();
        assertThat(response.getParameters().get("chat_id")).isEqualTo(TEST_CHAT_ID);
        assertThat(textOf(response)).contains("Привет!").contains("Я бот для отслеживания");
        assertThat(scrapperHttpClient.registeredChats).contains(TEST_CHAT_ID);
    }

    @Test
    void shouldReturnCommandListOnHelpCommand() {
        SendMessage response = dispatch("/help");

        assertThat(textOf(response))
                .contains("Доступные команды:")
                .contains("/start")
                .contains("/help")
                .contains("/track")
                .contains("/untrack")
                .contains("/list")
                .contains("/cancel");
    }

    @Test
    void shouldReturnErrorMessageOnUnknownCommand() {
        SendMessage response = dispatch("/abracadabra");

        assertThat(textOf(response)).isEqualTo(UNKNOWN_COMMAND_TEXT);
    }

    @Test
    void shouldRecordCommandMetrics() {
        dispatch("/help");
        dispatch("/abracadabra");

        assertThat(meterRegistry
                        .find("command_requests_total")
                        .tag("command", "/help")
                        .tag("request_type", "known_command")
                        .counter()
                        .count())
                .isEqualTo(1.0);
        assertThat(meterRegistry
                        .find("command_requests_total")
                        .tag("command", "unknown")
                        .tag("request_type", "unknown_command")
                        .counter()
                        .count())
                .isEqualTo(1.0);
        assertThat(meterRegistry
                        .find("command_duration_ms_total")
                        .tag("scope", "telegram_command")
                        .tag("scope_type", "/help")
                        .summary()
                        .count())
                .isEqualTo(1);
        assertThat(meterRegistry
                        .find("command_duration_ms_total")
                        .tag("scope", "telegram_command")
                        .tag("scope_type", "unknown")
                        .summary()
                        .count())
                .isEqualTo(1);
    }

    @Test
    void shouldIgnoreArgumentsForStartCommand() {
        SendMessage response = dispatch("   /start    firstArg secondArg   ");

        assertThat(textOf(response)).contains("Привет!").contains("Я бот для отслеживания");
        assertThat(scrapperHttpClient.registeredChats).contains(TEST_CHAT_ID);
    }

    @Test
    void shouldNormalizeHelpCommandWithSpaces() {
        SendMessage response = dispatch("    /help     ");

        assertThat(textOf(response))
                .contains("Доступные команды:")
                .contains("/start")
                .contains("/help");
    }

    @Test
    void shouldIgnoreArgumentsForHelpCommand() {
        SendMessage response = dispatch("/help   firstArg secondArg");

        assertThat(textOf(response))
                .contains("Доступные команды:")
                .contains("/start")
                .contains("/help")
                .contains("/track")
                .contains("/untrack")
                .contains("/list")
                .contains("/cancel");
    }

    @Test
    void shouldHandleTrackDialogue() {
        dispatch("/start");

        SendMessage askLink = dispatch("/track");
        SendMessage askTags = dispatch("https://github.com/octocat/Hello-World");
        SendMessage confirm = dispatch("work, docs");

        assertThat(textOf(askLink)).isEqualTo("Отправьте ссылку, которую нужно отслеживать.");
        assertThat(textOf(askTags)).contains("Теперь отправьте теги");
        assertThat(textOf(confirm)).isEqualTo("Ссылка добавлена в отслеживание.");
        assertThat(scrapperHttpClient.linksByChat.get(TEST_CHAT_ID)).hasSize(1);
        LinkResponse saved = scrapperHttpClient
                .linksByChat
                .get(TEST_CHAT_ID)
                .values()
                .iterator()
                .next();
        assertThat(saved.tags()).containsExactly("work", "docs");
    }

    @Test
    void shouldListLinksWithoutTag() {
        dispatch("/start");
        dispatch("/track");
        dispatch("https://github.com/octocat/Hello-World");
        dispatch("work, docs");

        SendMessage response = dispatch("/list");

        assertThat(textOf(response))
                .contains("https://github.com/octocat/Hello-World")
                .contains("work")
                .contains("docs");
    }

    @Test
    void shouldNotifyWhenTrackedListIsEmpty() {
        SendMessage response = dispatch("/list");

        assertThat(textOf(response)).isEqualTo("Список отслеживаемых ссылок пуст.");
        assertThat(scrapperHttpClient.registeredChats).contains(TEST_CHAT_ID);
    }

    @Test
    void shouldListLinksByTag() {
        dispatch("/start");
        dispatch("/track");
        dispatch("https://github.com/octocat/Hello-World");
        dispatch("work, docs");

        SendMessage response = dispatch("/list work");

        assertThat(textOf(response))
                .contains("https://github.com/octocat/Hello-World")
                .contains("work");
    }

    @Test
    void shouldNotifyOnInvalidTrackLink() {
        dispatch("/track");

        SendMessage response = dispatch("tbank://github.com/octocat/Hello-World");

        assertThat(textOf(response)).isEqualTo("Некорректная ссылка");
    }

    @Test
    void shouldNotifyOnUnsupportedGithubPath() {
        dispatch("/track");

        SendMessage response = dispatch("https://github.com/octocat");

        assertThat(textOf(response)).isEqualTo("Некорректная ссылка");
    }

    @Test
    void shouldNotifyWhenLinkAlreadyTracked() {
        dispatch("/start");
        dispatch("/track");
        dispatch("https://github.com/octocat/Hello-World");
        dispatch("work");
        dispatch("/track");
        dispatch("https://github.com/octocat/Hello-World");

        SendMessage response = dispatch("work");

        assertThat(textOf(response)).isEqualTo("Ссылка уже отслеживается");
    }

    @Test
    void shouldNotifyWhenLinkIsNotTrackedDuringUntrack() {
        dispatch("/start");
        SendMessage askLink = dispatch("/untrack");
        SendMessage response = dispatch("https://github.com/octocat/Hello-World");

        assertThat(textOf(askLink)).isEqualTo("Отправьте ссылку, которую нужно перестать отслеживать.");
        assertThat(textOf(response)).isEqualTo("Такая ссылка не отслеживается.");
    }

    private SendMessage dispatch(String text) {
        return dispatcher.dispatch(update(text));
    }

    private Update update(String text) {
        return BotUtils.parseUpdate("""
                {
                  "update_id": 1,
                  "message": {
                    "message_id": 1,
                    "chat": { "id": %d, "type": "private" },
                    "date": 1234567890,
                    "text": "%s"
                  }
                }
                """.formatted(TEST_CHAT_ID, escape(text)));
    }

    private String escape(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private static String textOf(SendMessage message) {
        return (String) message.getParameters().get("text");
    }

    private static final class FakeScrapperHttpClient implements ScrapperHttpClient {
        private final List<Long> registeredChats = new ArrayList<>();
        private final Map<Long, Map<URI, LinkResponse>> linksByChat = new LinkedHashMap<>();
        private long sequence;

        @Override
        public void registerChat(long chatId) {
            registeredChats.add(chatId);
            linksByChat.computeIfAbsent(chatId, ignored -> new LinkedHashMap<>());
        }

        @Override
        public void deleteChat(long chatId) {
            linksByChat.remove(chatId);
        }

        @Override
        public ListLinksResponse getLinks(long chatId, String tag) {
            Map<URI, LinkResponse> chatLinks = linksByChat.get(chatId);
            if (chatLinks == null) {
                throw HttpClientErrorException.create(
                        HttpStatus.NOT_FOUND, "Chat not found", HttpHeaders.EMPTY, null, null);
            }
            List<LinkResponse> links = chatLinks.values().stream()
                    .filter(link -> tag == null || link.tags().contains(tag))
                    .toList();
            return new ListLinksResponse(links, links.size());
        }

        @Override
        public LinkResponse addLink(long chatId, AddLinkRequest request) {
            Map<URI, LinkResponse> chatLinks = linksByChat.computeIfAbsent(chatId, ignored -> new LinkedHashMap<>());
            if (chatLinks.containsKey(request.link())) {
                throw HttpClientErrorException.create(
                        HttpStatus.CONFLICT, "Link already tracked", HttpHeaders.EMPTY, null, null);
            }
            LinkResponse response = new LinkResponse(++sequence, request.link(), request.tags(), request.filters());
            chatLinks.put(request.link(), response);
            return response;
        }

        @Override
        public LinkResponse removeLink(long chatId, RemoveLinkRequest request) {
            Map<URI, LinkResponse> chatLinks = linksByChat.get(chatId);
            if (chatLinks == null || !chatLinks.containsKey(request.link())) {
                throw HttpClientErrorException.create(
                        HttpStatus.NOT_FOUND, "Link not found", HttpHeaders.EMPTY, null, null);
            }
            return chatLinks.remove(request.link());
        }
    }
}
