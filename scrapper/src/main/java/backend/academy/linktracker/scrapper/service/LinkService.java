package backend.academy.linktracker.scrapper.service;

import static java.util.stream.Collectors.collectingAndThen;
import static java.util.stream.Collectors.toCollection;

import backend.academy.linktracker.scrapper.links.ChatTrackedLink;
import backend.academy.linktracker.scrapper.links.NewTrackedLink;
import backend.academy.linktracker.scrapper.links.TrackedLink;
import backend.academy.linktracker.scrapper.repository.table.ChatsTableRepository;
import backend.academy.linktracker.scrapper.repository.table.LinksTableRepository;
import backend.academy.linktracker.scrapper.repository.table.SubscriptionFiltersTableRepository;
import backend.academy.linktracker.scrapper.repository.table.SubscriptionsTableRepository;
import backend.academy.linktracker.scrapper.repository.table.model.LinkRow;
import backend.academy.linktracker.scrapper.repository.table.model.SubscriptionRow;
import java.net.URI;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class LinkService {
    private final ChatsTableRepository chatsTableRepository;
    private final LinksTableRepository linksTableRepository;
    private final SubscriptionsTableRepository subscriptionsTableRepository;
    private final SubscriptionFiltersTableRepository subscriptionFiltersTableRepository;
    private final TagService tagService;

    @Transactional(readOnly = true)
    public Optional<TrackedLink> findByUrl(long chatId, URI url) {
        Optional<Long> chatDbId = chatsTableRepository.findIdByChatId(chatId);
        Optional<Long> linkId = linksTableRepository.findIdByUrl(url);
        if (chatDbId.isEmpty() || linkId.isEmpty()) {
            return Optional.empty();
        }
        long resolvedChatDbId = chatDbId.orElseThrow();
        long resolvedLinkId = linkId.orElseThrow();
        return subscriptionsTableRepository
                .findIdByChatIdAndLinkId(resolvedChatDbId, resolvedLinkId)
                .map(this::buildTrackedLink);
    }

    @Transactional(readOnly = true)
    public List<TrackedLink> findAll(long chatId) {
        long chatDbId = requireChatDbId(chatId);
        return subscriptionsTableRepository.findIdsByChatId(chatDbId).stream()
                .map(this::buildTrackedLink)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<TrackedLink> findAllByTag(long chatId, String tag) {
        long chatDbId = requireChatDbId(chatId);
        return subscriptionsTableRepository.findIdsByChatId(chatDbId).stream()
                .filter(subscriptionId ->
                        tagService.getSubscriptionTagNames(subscriptionId).contains(tag))
                .map(this::buildTrackedLink)
                .toList();
    }

    @Transactional
    public TrackedLink save(long chatId, NewTrackedLink link) {
        long chatDbId = requireChatDbId(chatId);
        long linkId = linksTableRepository.upsertAndReturnId(link.url(), link.lastUpdatedAt());
        long subscriptionId = subscriptionsTableRepository.upsertAndReturnId(chatDbId, linkId);
        tagService.replaceSubscriptionTags(chatDbId, subscriptionId, normalizeValues(link.tags()));
        replaceFilters(subscriptionId, link.filters());
        return buildTrackedLink(subscriptionId);
    }

    @Transactional
    public Optional<TrackedLink> remove(long chatId, URI url) {
        Optional<TrackedLink> trackedLink = findByUrl(chatId, url);
        if (trackedLink.isEmpty()) {
            return Optional.empty();
        }
        long chatDbId = requireChatDbId(chatId);
        long linkId = linksTableRepository.findIdByUrl(url).orElseThrow();
        subscriptionsTableRepository.deleteByChatIdAndLinkId(chatDbId, linkId);
        tagService.deleteUnusedTags();
        linksTableRepository.deleteUnused();
        return trackedLink;
    }

    @Transactional
    public void removeAllByChat(long chatDbId) {
        subscriptionsTableRepository.deleteAllByChatId(chatDbId);
        tagService.deleteUnusedTags();
        linksTableRepository.deleteUnused();
    }

    @Transactional(readOnly = true)
    public List<ChatTrackedLink> findSubscriptions(int limit, int offset) {
        return subscriptionsTableRepository.findPageIds(limit, offset).stream()
                .map(subscriptionId -> {
                    SubscriptionRow subscription = subscriptionsTableRepository
                            .findById(subscriptionId)
                            .orElseThrow();
                    long chatId = chatsTableRepository
                            .findChatIdById(subscription.chatId())
                            .orElseThrow();
                    return new ChatTrackedLink(chatId, buildTrackedLink(subscription.id()));
                })
                .toList();
    }

    private void replaceFilters(long subscriptionId, List<String> filters) {
        subscriptionFiltersTableRepository.deleteBySubscriptionId(subscriptionId);
        for (String filter : normalizeValues(filters)) {
            subscriptionFiltersTableRepository.insert(subscriptionId, filter);
        }
    }

    private TrackedLink buildTrackedLink(long subscriptionId) {
        SubscriptionRow subscription =
                subscriptionsTableRepository.findById(subscriptionId).orElseThrow();
        LinkRow link = linksTableRepository.findById(subscription.linkId()).orElseThrow();
        List<String> tags = tagService.getSubscriptionTagNames(subscriptionId);
        List<String> filters = subscriptionFiltersTableRepository.findFilterValuesBySubscriptionId(subscriptionId);
        return new TrackedLink(link.id(), link.url(), tags, filters, link.lastUpdatedAt());
    }

    private long requireChatDbId(long chatId) {
        return chatsTableRepository
                .findIdByChatId(chatId)
                .orElseThrow(() -> new IllegalStateException("Chat record is missing: " + chatId));
    }

    private static List<String> normalizeValues(List<String> values) {
        if (values == null || values.isEmpty()) {
            return List.of();
        }
        return values.stream()
                .filter(value -> value != null && !value.isBlank())
                .collect(collectingAndThen(toCollection(LinkedHashSet::new), List::copyOf));
    }
}
