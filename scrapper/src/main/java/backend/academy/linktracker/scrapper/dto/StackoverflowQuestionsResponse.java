package backend.academy.linktracker.scrapper.dto;

import java.util.List;

public record StackoverflowQuestionsResponse(List<StackoverflowQuestionItem> items) {}
