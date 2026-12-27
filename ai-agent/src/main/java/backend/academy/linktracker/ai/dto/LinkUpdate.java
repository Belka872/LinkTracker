package backend.academy.linktracker.ai.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.List;

public record LinkUpdate(
        @Positive long id,
        @NotBlank String url,
        String description,
        String author,
        @NotEmpty List<@NotNull @Positive Long> tgChatIds) {}
