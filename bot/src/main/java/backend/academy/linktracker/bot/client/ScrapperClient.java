package backend.academy.linktracker.bot.client;

import backend.academy.linktracker.bot.dto.AddLinkRequest;
import backend.academy.linktracker.bot.dto.LinkResponse;
import backend.academy.linktracker.bot.dto.ListLinksResponse;
import backend.academy.linktracker.bot.dto.RemoveLinkRequest;
import backend.academy.linktracker.bot.metrics.BotMetrics;
import java.net.URI;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ScrapperClient {
    private final ScrapperHttpClient httpClient;
    private final BotMetrics metrics;

    public void registerChat(long chatId) {
        metrics.timeCommand("scrapper_sync_api", "registerChat", () -> {
            httpClient.registerChat(chatId);
            return null;
        });
    }

    public ListLinksResponse listLinks(long chatId, String tag) {
        return metrics.timeCommand("scrapper_sync_api", "getLinks", () -> httpClient.getLinks(chatId, tag));
    }

    public LinkResponse addLink(long chatId, URI link, List<String> tags, List<String> filters) {
        return metrics.timeCommand(
                "scrapper_sync_api",
                "addLink",
                () -> httpClient.addLink(chatId, new AddLinkRequest(link, tags, filters)));
    }

    public LinkResponse removeLink(long chatId, URI link) {
        return metrics.timeCommand(
                "scrapper_sync_api", "removeLink", () -> httpClient.removeLink(chatId, new RemoveLinkRequest(link)));
    }
}
