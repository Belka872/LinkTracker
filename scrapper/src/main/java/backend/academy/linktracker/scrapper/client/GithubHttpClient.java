package backend.academy.linktracker.scrapper.client;

import backend.academy.linktracker.scrapper.dto.GithubIssueItem;
import backend.academy.linktracker.scrapper.dto.GithubRepositoryResponse;
import java.util.List;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

@HttpExchange(accept = "application/vnd.github+json")
public interface GithubHttpClient {

    @GetExchange("/repos/{owner}/{repo}")
    GithubRepositoryResponse getRepository(@PathVariable String owner, @PathVariable String repo);

    @GetExchange("/repos/{owner}/{repo}/issues")
    List<GithubIssueItem> getIssues(
            @PathVariable String owner,
            @PathVariable String repo,
            @RequestParam("state") String state,
            @RequestParam("since") String since,
            @RequestParam("per_page") int perPage);
}
