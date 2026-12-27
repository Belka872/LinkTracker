package backend.academy.linktracker.scrapper.service;

import backend.academy.linktracker.scrapper.dto.LinkUpdate;
import backend.academy.linktracker.scrapper.links.NewTrackedLink;
import backend.academy.linktracker.scrapper.links.TrackedLink;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class LinkUpdateCommitService {
    private final LinkService linkService;
    private final NotificationSender notificationSender;

    @Transactional
    public void commitLinkUpdates(
            Map<Long, TrackedLink> chatLinks, Instant newLastUpdatedAt, List<LinkUpdate> updates) {
        for (LinkUpdate update : updates) {
            notificationSender.sendLinkUpdate(update);
        }

        chatLinks.forEach((chatId, trackedLink) -> {
            NewTrackedLink updated =
                    new NewTrackedLink(trackedLink.url(), trackedLink.tags(), trackedLink.filters(), newLastUpdatedAt);
            linkService.save(chatId, updated);
        });
    }
}
