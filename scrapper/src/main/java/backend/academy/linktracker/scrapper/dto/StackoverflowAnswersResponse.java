package backend.academy.linktracker.scrapper.dto;

import java.util.List;

public record StackoverflowAnswersResponse(List<StackoverflowAnswerItem> items) {}
