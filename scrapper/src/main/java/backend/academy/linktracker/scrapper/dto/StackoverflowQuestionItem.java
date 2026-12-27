package backend.academy.linktracker.scrapper.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record StackoverflowQuestionItem(
        @JsonProperty("question_id") Long questionId,

        @JsonProperty("title") String title,

        @JsonProperty("last_activity_date") Long lastActivityDate,

        @JsonProperty("last_edit_date") Long lastEditDate) {}
