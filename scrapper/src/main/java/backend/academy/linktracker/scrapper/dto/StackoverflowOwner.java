package backend.academy.linktracker.scrapper.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record StackoverflowOwner(
        @JsonProperty("display_name") String displayName) {}
