package backend.academy.linktracker.scrapper.dto;

import jakarta.validation.constraints.NotBlank;

public record UpdateTagRequest(@NotBlank String name) {}
