package backend.academy.linktracker.scrapper.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.OffsetDateTime;
import java.util.Map;

public record GithubIssueItem(
        @JsonProperty("number") Long number,

        @JsonProperty("title") String title,

        @JsonProperty("user") GithubUser user,

        @JsonProperty("created_at") OffsetDateTime createdAt,

        @JsonProperty("updated_at") OffsetDateTime updatedAt,

        @JsonProperty("body") String body,

        @JsonProperty("html_url") String htmlUrl,

        @JsonProperty("pull_request") Map<String, Object> pullRequest) {}
