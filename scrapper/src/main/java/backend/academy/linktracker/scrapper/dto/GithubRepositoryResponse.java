package backend.academy.linktracker.scrapper.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.OffsetDateTime;

public record GithubRepositoryResponse(
        @JsonProperty("updated_at") OffsetDateTime updatedAt,

        @JsonProperty("pushed_at") OffsetDateTime pushedAt) {}
