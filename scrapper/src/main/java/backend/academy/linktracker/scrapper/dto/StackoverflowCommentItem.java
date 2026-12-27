package backend.academy.linktracker.scrapper.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record StackoverflowCommentItem(
        @JsonProperty("comment_id") Long commentId,

        @JsonProperty("owner") StackoverflowOwner owner,

        @JsonProperty("creation_date") Long creationDate,

        @JsonProperty("body") String body) {}
