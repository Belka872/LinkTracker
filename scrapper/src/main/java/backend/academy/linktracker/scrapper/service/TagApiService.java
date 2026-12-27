package backend.academy.linktracker.scrapper.service;

import backend.academy.linktracker.scrapper.dto.AddTagRequest;
import backend.academy.linktracker.scrapper.dto.ListTagsResponse;
import backend.academy.linktracker.scrapper.dto.TagResponse;
import backend.academy.linktracker.scrapper.dto.UpdateTagRequest;
import backend.academy.linktracker.scrapper.exceptions.TagNotFoundException;
import backend.academy.linktracker.scrapper.links.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class TagApiService {
    private final TagService tagService;

    public ListTagsResponse listTags(long chatId) {
        List<TagResponse> tags =
                tagService.findAll(chatId).stream().map(this::toTagResponse).toList();
        return new ListTagsResponse(tags, tags.size());
    }

    public TagResponse getTag(long chatId, long tagId) {
        return tagService
                .findById(chatId, tagId)
                .map(this::toTagResponse)
                .orElseThrow(() -> new TagNotFoundException("Tag not found: " + tagId));
    }

    public TagResponse addTag(long chatId, AddTagRequest request) {
        return toTagResponse(tagService.add(chatId, request.name()));
    }

    public TagResponse updateTag(long chatId, long tagId, UpdateTagRequest request) {
        return toTagResponse(tagService.update(chatId, tagId, request.name()));
    }

    public void deleteTag(long chatId, long tagId) {
        tagService.remove(chatId, tagId);
    }

    private TagResponse toTagResponse(Tag tag) {
        return new TagResponse(tag.id(), tag.name());
    }
}
