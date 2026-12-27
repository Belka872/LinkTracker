package backend.academy.linktracker.bot.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.net.URI;
import java.util.List;

public record LinkUpdate(
        @Positive long id,
        @NotNull URI url,
        @NotBlank String description,
        @NotEmpty List<@NotNull @Positive Long> tgChatIds) {}
