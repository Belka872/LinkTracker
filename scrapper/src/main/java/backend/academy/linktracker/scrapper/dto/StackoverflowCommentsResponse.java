package backend.academy.linktracker.scrapper.dto;

import java.util.List;

public record StackoverflowCommentsResponse(List<StackoverflowCommentItem> items) {}
