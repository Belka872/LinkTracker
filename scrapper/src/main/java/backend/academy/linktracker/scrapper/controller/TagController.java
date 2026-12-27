package backend.academy.linktracker.scrapper.controller;

import backend.academy.linktracker.scrapper.dto.AddTagRequest;
import backend.academy.linktracker.scrapper.dto.ListTagsResponse;
import backend.academy.linktracker.scrapper.dto.TagResponse;
import backend.academy.linktracker.scrapper.dto.UpdateTagRequest;
import backend.academy.linktracker.scrapper.service.TagApiService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class TagController {
    private final TagApiService tagService;

    @GetMapping("/tags")
    public ResponseEntity<ListTagsResponse> listTags(@RequestHeader("Tg-Chat-Id") long chatId) {
        return ResponseEntity.ok(tagService.listTags(chatId));
    }

    @GetMapping("/tags/{id}")
    public ResponseEntity<TagResponse> getTag(
            @RequestHeader("Tg-Chat-Id") long chatId, @PathVariable("id") long tagId) {
        return ResponseEntity.ok(tagService.getTag(chatId, tagId));
    }

    @PostMapping("/tags")
    public ResponseEntity<TagResponse> addTag(
            @RequestHeader("Tg-Chat-Id") long chatId, @Valid @RequestBody AddTagRequest request) {
        return ResponseEntity.ok(tagService.addTag(chatId, request));
    }

    @PutMapping("/tags/{id}")
    public ResponseEntity<TagResponse> updateTag(
            @RequestHeader("Tg-Chat-Id") long chatId,
            @PathVariable("id") long tagId,
            @Valid @RequestBody UpdateTagRequest request) {
        return ResponseEntity.ok(tagService.updateTag(chatId, tagId, request));
    }

    @DeleteMapping("/tags/{id}")
    public ResponseEntity<Void> deleteTag(@RequestHeader("Tg-Chat-Id") long chatId, @PathVariable("id") long tagId) {
        tagService.deleteTag(chatId, tagId);
        return ResponseEntity.ok().build();
    }
}
