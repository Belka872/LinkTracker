package backend.academy.linktracker.scrapper;

import backend.academy.linktracker.scrapper.client.BotHttpClient;
import backend.academy.linktracker.scrapper.dto.LinkUpdate;
import backend.academy.linktracker.scrapper.service.NotificationSender;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

class CapturingBotHttpClient implements BotHttpClient, NotificationSender {
    private final List<LinkUpdate> updates = new CopyOnWriteArrayList<>();
    private volatile boolean failOnSend;

    @Override
    public void sendUpdate(LinkUpdate linkUpdate) {
        if (failOnSend) {
            throw new IllegalStateException("Bot is unavailable");
        }
        updates.add(linkUpdate);
    }

    @Override
    public void sendLinkUpdate(LinkUpdate update) {
        if (failOnSend) {
            throw new IllegalStateException("Bot is unavailable");
        }
        updates.add(update);
    }

    List<LinkUpdate> updates() {
        return List.copyOf(updates);
    }

    void setFailOnSend(boolean shouldFail) {
        failOnSend = shouldFail;
    }

    void reset() {
        failOnSend = false;
        updates.clear();
    }
}
