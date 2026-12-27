package backend.academy.linktracker.scrapper.service;

import backend.academy.linktracker.scrapper.exceptions.ChatNotFoundException;
import backend.academy.linktracker.scrapper.exceptions.TagAlreadyExistsException;
import backend.academy.linktracker.scrapper.exceptions.TagNotFoundException;
import backend.academy.linktracker.scrapper.links.Tag;
import backend.academy.linktracker.scrapper.repository.table.ChatTagsTableRepository;
import backend.academy.linktracker.scrapper.repository.table.ChatsTableRepository;
import backend.academy.linktracker.scrapper.repository.table.SubscriptionTagsTableRepository;
import backend.academy.linktracker.scrapper.repository.table.SubscriptionsTableRepository;
import backend.academy.linktracker.scrapper.repository.table.TagsTableRepository;
import backend.academy.linktracker.scrapper.repository.table.model.TagRow;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class TagService {
    private final ChatsTableRepository chatsTableRepository;
    private final TagsTableRepository tagsTableRepository;
    private final ChatTagsTableRepository chatTagsTableRepository;
    private final SubscriptionTagsTableRepository subscriptionTagsTableRepository;
    private final SubscriptionsTableRepository subscriptionsTableRepository;

    @Transactional(readOnly = true)
    public List<Tag> findAll(long chatId) {
        requireChatExists(chatId);
        long chatDbId = requireChatDbId(chatId);
        return tagsTableRepository.findAllByIds(chatTagsTableRepository.findTagIdsByChatId(chatDbId)).stream()
                .map(this::toTag)
                .toList();
    }

    @Transactional(readOnly = true)
    public Optional<Tag> findById(long chatId, long id) {
        requireChatExists(chatId);
        long chatDbId = requireChatDbId(chatId);
        if (!chatTagsTableRepository.existsByChatIdAndTagId(chatDbId, id)) {
            return Optional.empty();
        }
        return tagsTableRepository.findById(id).map(this::toTag);
    }

    @Transactional
    public Tag add(long chatId, String name) {
        requireChatExists(chatId);
        long chatDbId = requireChatDbId(chatId);
        String tagName = requireName(name);
        Optional<Long> existingTagId = tagsTableRepository.findIdByName(tagName);
        if (existingTagId.isPresent()
                && chatTagsTableRepository.existsByChatIdAndTagId(chatDbId, existingTagId.orElseThrow())) {
            throw new TagAlreadyExistsException("Tag already exists: " + tagName);
        }
        long tagId = tagsTableRepository.upsertAndReturnId(tagName);
        chatTagsTableRepository.insert(chatDbId, tagId);
        return new Tag(tagId, tagName);
    }

    @Transactional
    public Tag update(long chatId, long id, String newName) {
        requireChatExists(chatId);
        long chatDbId = requireChatDbId(chatId);
        TagRow existing =
                findChatTagRow(chatDbId, id).orElseThrow(() -> new TagNotFoundException("Tag not found: " + id));
        String tagName = requireName(newName);
        if (existing.name().equals(tagName)) {
            return toTag(existing);
        }
        Optional<Long> existingNewTagId = tagsTableRepository.findIdByName(tagName);
        if (existingNewTagId.isPresent()
                && chatTagsTableRepository.existsByChatIdAndTagId(chatDbId, existingNewTagId.orElseThrow())) {
            throw new TagAlreadyExistsException("Tag already exists: " + tagName);
        }
        long newTagId = tagsTableRepository.upsertAndReturnId(tagName);
        chatTagsTableRepository.deleteByChatIdAndTagId(chatDbId, id);
        chatTagsTableRepository.insert(chatDbId, newTagId);
        for (long subscriptionId : subscriptionsTableRepository.findIdsByChatId(chatDbId)) {
            List<Long> tagIds = subscriptionTagsTableRepository.findTagIdsBySubscriptionId(subscriptionId);
            if (!tagIds.contains(id)) {
                continue;
            }
            subscriptionTagsTableRepository.insert(subscriptionId, newTagId);
            subscriptionTagsTableRepository.deleteBySubscriptionIdAndTagId(subscriptionId, id);
        }
        tagsTableRepository.deleteUnused();
        return new Tag(newTagId, tagName);
    }

    @Transactional
    public void remove(long chatId, long id) {
        requireChatExists(chatId);
        long chatDbId = requireChatDbId(chatId);
        if (findChatTagRow(chatDbId, id).isEmpty()) {
            throw new TagNotFoundException("Tag not found: " + id);
        }
        for (long subscriptionId : subscriptionsTableRepository.findIdsByChatId(chatDbId)) {
            subscriptionTagsTableRepository.deleteBySubscriptionIdAndTagId(subscriptionId, id);
        }
        chatTagsTableRepository.deleteByChatIdAndTagId(chatDbId, id);
        tagsTableRepository.deleteUnused();
    }

    @Transactional
    public void removeAllByChat(long chatId) {
        long chatDbId = requireChatDbId(chatId);
        for (long subscriptionId : subscriptionsTableRepository.findIdsByChatId(chatDbId)) {
            subscriptionTagsTableRepository.deleteBySubscriptionId(subscriptionId);
        }
        chatTagsTableRepository.deleteAllByChatId(chatDbId);
        tagsTableRepository.deleteUnused();
    }

    public long ensureTagForChat(long chatDbId, String tagName) {
        long tagId = tagsTableRepository.upsertAndReturnId(tagName);
        chatTagsTableRepository.insert(chatDbId, tagId);
        return tagId;
    }

    public void replaceSubscriptionTags(long chatDbId, long subscriptionId, List<String> tags) {
        subscriptionTagsTableRepository.deleteBySubscriptionId(subscriptionId);
        for (String tag : tags) {
            long tagId = ensureTagForChat(chatDbId, tag);
            subscriptionTagsTableRepository.insert(subscriptionId, tagId);
        }
    }

    public List<String> getSubscriptionTagNames(long subscriptionId) {
        List<Long> tagIds = subscriptionTagsTableRepository.findTagIdsBySubscriptionId(subscriptionId);
        if (tagIds.isEmpty()) {
            return List.of();
        }
        return tagsTableRepository.findAllByIds(tagIds).stream()
                .map(TagRow::name)
                .toList();
    }

    public void deleteUnusedTags() {
        tagsTableRepository.deleteUnused();
    }

    private void requireChatExists(long chatId) {
        if (!chatsTableRepository.existsByChatId(chatId)) {
            throw new ChatNotFoundException("Invalid chat id: " + chatId);
        }
    }

    private long requireChatDbId(long chatId) {
        return chatsTableRepository
                .findIdByChatId(chatId)
                .orElseThrow(() -> new IllegalStateException("Chat record is missing: " + chatId));
    }

    private Optional<TagRow> findChatTagRow(long chatDbId, long tagId) {
        if (!chatTagsTableRepository.existsByChatIdAndTagId(chatDbId, tagId)) {
            return Optional.empty();
        }
        return tagsTableRepository.findById(tagId);
    }

    private String requireName(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Tag name must not be blank");
        }
        return name;
    }

    private Tag toTag(TagRow row) {
        return new Tag(row.id(), row.name());
    }
}
