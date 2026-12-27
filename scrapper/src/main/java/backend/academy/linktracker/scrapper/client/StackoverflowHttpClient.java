package backend.academy.linktracker.scrapper.client;

import backend.academy.linktracker.scrapper.dto.StackoverflowAnswersResponse;
import backend.academy.linktracker.scrapper.dto.StackoverflowCommentsResponse;
import backend.academy.linktracker.scrapper.dto.StackoverflowQuestionsResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.annotation.GetExchange;

public interface StackoverflowHttpClient {

    @GetExchange("/questions/{id}")
    StackoverflowQuestionsResponse getQuestion(
            @PathVariable long id,
            @RequestParam("site") String site,
            @RequestParam(name = "key", required = false) String key,
            @RequestParam(name = "access_token", required = false) String accessToken);

    @GetExchange("/questions/{id}/answers")
    StackoverflowAnswersResponse getAnswers(
            @PathVariable long id,
            @RequestParam("site") String site,
            @RequestParam("fromdate") long fromdate,
            @RequestParam("order") String order,
            @RequestParam("sort") String sort,
            @RequestParam("filter") String filter,
            @RequestParam(name = "key", required = false) String key,
            @RequestParam(name = "access_token", required = false) String accessToken);

    @GetExchange("/questions/{id}/comments")
    StackoverflowCommentsResponse getComments(
            @PathVariable long id,
            @RequestParam("site") String site,
            @RequestParam("fromdate") long fromdate,
            @RequestParam("order") String order,
            @RequestParam("sort") String sort,
            @RequestParam("filter") String filter,
            @RequestParam(name = "key", required = false) String key,
            @RequestParam(name = "access_token", required = false) String accessToken);
}
