package backend.academy.linktracker.scrapper.client;

import backend.academy.linktracker.scrapper.dto.GithubIssueItem;
import backend.academy.linktracker.scrapper.dto.GithubRepositoryResponse;
import backend.academy.linktracker.scrapper.dto.RepositoryInfo;
import backend.academy.linktracker.scrapper.links.LinkCheckResult;
import backend.academy.linktracker.scrapper.links.LinkUpdateEntry;
import backend.academy.linktracker.scrapper.links.UpdateType;
import backend.academy.linktracker.scrapper.service.LinkMessageFormatter;
import java.net.URI;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;

@Component
@RequiredArgsConstructor
public class GithubLinkClient implements LinkClient {

    private static final Pattern REPO_PATTERN =
            Pattern.compile("^https?://(www\\.)?github\\.com/[^/]+/[^/]+/?$", Pattern.CASE_INSENSITIVE);
    private static final String ISSUE_STATE_ALL = "all";
    private static final String UNKNOWN_AUTHOR = "unknown";
    private static final int PREVIEW_MAX_LENGTH = 200;
    private static final int ISSUES_PER_PAGE = 50;

    private final GithubHttpClient githubHttpClient;
    private final LinkMessageFormatter formatter;

    @Override
    public boolean supports(URI url) {
        return REPO_PATTERN.matcher(url.toString()).matches();
    }

    @Override
    public Instant getLastUpdatedAt(URI uri) {
        RepositoryInfo repository = repositoryGetInfo(uri);

        GithubRepositoryResponse response;
        try {
            response = githubHttpClient.getRepository(repository.owner(), repository.repo());
        } catch (HttpClientErrorException.NotFound e) {
            throw new IllegalArgumentException("GitHub repository not found: " + uri, e);
        } catch (HttpClientErrorException e) {
            throw new IllegalArgumentException(
                    "Failed to access GitHub repository: " + uri + " (" + e.getStatusCode() + ")", e);
        }

        if (response.pushedAt() != null) {
            return response.pushedAt().toInstant();
        }
        if (response.updatedAt() != null) {
            return response.updatedAt().toInstant();
        }
        throw new IllegalArgumentException("GitHub repository has no update time: " + uri);
    }

    @Override
    public LinkCheckResult checkForUpdates(URI url, Instant since) {
        RepositoryInfo repository = repositoryGetInfo(url);

        List<GithubIssueItem> issues = githubHttpClient.getIssues(
                repository.owner(), repository.repo(), ISSUE_STATE_ALL, since.toString(), ISSUES_PER_PAGE);

        if (issues == null || issues.isEmpty()) {
            return LinkCheckResult.noUpdates();
        }

        List<LinkUpdateEntry> entries = new ArrayList<>();
        Instant maxTime = since;

        for (GithubIssueItem item : issues) {
            Instant itemUpdatedAt = item.updatedAt() != null
                    ? item.updatedAt().toInstant()
                    : item.createdAt() != null ? item.createdAt().toInstant() : since;
            if (itemUpdatedAt.isAfter(maxTime)) {
                maxTime = itemUpdatedAt;
            }

            Instant createdAt = item.createdAt() != null ? item.createdAt().toInstant() : null;
            if (createdAt == null || !createdAt.isAfter(since)) {
                continue;
            }

            UpdateType type = item.pullRequest() != null && !item.pullRequest().isEmpty()
                    ? UpdateType.NEW_PR
                    : UpdateType.NEW_ISSUE;
            String preview = formatter.crop(item.body(), PREVIEW_MAX_LENGTH);
            String author = item.user() != null ? item.user().login() : UNKNOWN_AUTHOR;

            entries.add(new LinkUpdateEntry(type, item.title(), author, createdAt, preview));
        }

        return LinkCheckResult.withUpdates(maxTime.plusSeconds(1), entries);
    }

    private static RepositoryInfo repositoryGetInfo(URI uri) {
        List<String> parts = Arrays.stream(uri.getPath().split("/"))
                .filter(s -> !s.isBlank())
                .toList();
        return new RepositoryInfo(parts.get(0), parts.get(1));
    }
}
