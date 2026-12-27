package backend.academy.linktracker.scrapper.service;

import static backend.academy.linktracker.scrapper.configuration.ValkeyCacheConfiguration.LINK_LIST_CACHE;

import backend.academy.linktracker.scrapper.client.LinkClient;
import backend.academy.linktracker.scrapper.dto.AddLinkRequest;
import backend.academy.linktracker.scrapper.dto.LinkResponse;
import backend.academy.linktracker.scrapper.dto.ListLinksResponse;
import backend.academy.linktracker.scrapper.dto.RemoveLinkRequest;
import backend.academy.linktracker.scrapper.exceptions.ChatNotFoundException;
import backend.academy.linktracker.scrapper.exceptions.InvalidLinkException;
import backend.academy.linktracker.scrapper.exceptions.LinkAlreadyTrackedException;
import backend.academy.linktracker.scrapper.exceptions.LinkNotFoundException;
import backend.academy.linktracker.scrapper.exceptions.UnsupportedLinkException;
import backend.academy.linktracker.scrapper.links.NewTrackedLink;
import backend.academy.linktracker.scrapper.links.TrackedLink;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ScrapperService {
    private final ChatService chatService;
    private final LinkService linkService;
    private final List<LinkClient> linkClients;

    public void registerChat(long chatId) {
        chatService.registerChat(chatId);
    }

    @Transactional
    @CacheEvict(cacheNames = LINK_LIST_CACHE, key = "#chatId")
    public void deleteChat(long chatId) {
        chatService.deleteChat(chatId);
    }

    @Cacheable(cacheNames = LINK_LIST_CACHE, key = "#chatId", condition = "#tag == null || #tag.isBlank()", sync = true)
    public ListLinksResponse listLinks(long chatId, String tag) {
        requireChatExists(chatId);
        List<LinkResponse> links;
        if (tag == null || tag.isBlank()) {
            links = linkService.findAll(chatId).stream()
                    .map(this::toLinkResponse)
                    .toList();
        } else {
            links = linkService.findAllByTag(chatId, tag).stream()
                    .map(this::toLinkResponse)
                    .toList();
        }
        return new ListLinksResponse(links, links.size());
    }

    @Transactional
    @CacheEvict(cacheNames = LINK_LIST_CACHE, key = "#chatId")
    public LinkResponse addLink(long chatId, AddLinkRequest request) {
        requireChatExists(chatId);
        URI link = requireLink(request.link());
        LinkClient client = linkClients.stream()
                .filter(c -> c.supports(link))
                .findFirst()
                .orElseThrow(() -> new UnsupportedLinkException("Unsupported link: " + link));
        if (linkService.findByUrl(chatId, link).isPresent()) {
            throw new LinkAlreadyTrackedException("Invalid link" + link);
        }
        Instant lastUpdatedAt = client.getLastUpdatedAt(link);
        NewTrackedLink trackedLink =
                new NewTrackedLink(link, safeList(request.tags()), safeList(request.filters()), lastUpdatedAt);
        TrackedLink savedLink = linkService.save(chatId, trackedLink);
        return toLinkResponse(savedLink);
    }

    @Transactional
    @CacheEvict(cacheNames = LINK_LIST_CACHE, key = "#chatId")
    public LinkResponse deleteLink(long chatId, RemoveLinkRequest request) {
        requireChatExists(chatId);
        URI link = requireLink(request.link());
        return linkService
                .remove(chatId, link)
                .map(this::toLinkResponse)
                .orElseThrow(() -> new LinkNotFoundException("Invalid link: " + link));
    }

    private void requireChatExists(long chatId) {
        if (!chatService.exists(chatId)) {
            throw new ChatNotFoundException("Invalid chat id: " + chatId);
        }
    }

    private LinkResponse toLinkResponse(TrackedLink trackedLink) {
        return new LinkResponse(trackedLink.id(), trackedLink.url(), trackedLink.tags(), trackedLink.filters());
    }

    private List<String> safeList(List<String> values) {
        if (values == null) {
            return List.of();
        }
        return List.copyOf(values);
    }

    private URI requireLink(URI link) {
        if (link == null) {
            throw new InvalidLinkException("Invalid link");
        }
        return link;
    }
}
