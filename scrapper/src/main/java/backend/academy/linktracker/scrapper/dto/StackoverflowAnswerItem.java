package backend.academy.linktracker.scrapper.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record StackoverflowAnswerItem(
        @JsonProperty("answer_id") Long answerId,

        @JsonProperty("owner") StackoverflowOwner owner,

        @JsonProperty("creation_date") Long creationDate,

        @JsonProperty("body") String body) {}
