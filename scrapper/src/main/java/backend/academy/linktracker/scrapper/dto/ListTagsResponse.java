package backend.academy.linktracker.scrapper.dto;

import java.util.List;

public record ListTagsResponse(List<TagResponse> tags, int size) {}
