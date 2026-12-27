package backend.academy.linktracker.scrapper.client;

import backend.academy.linktracker.scrapper.dto.StackoverflowAnswerItem;
import backend.academy.linktracker.scrapper.dto.StackoverflowAnswersResponse;
import backend.academy.linktracker.scrapper.dto.StackoverflowCommentItem;
import backend.academy.linktracker.scrapper.dto.StackoverflowCommentsResponse;
import backend.academy.linktracker.scrapper.dto.StackoverflowQuestionItem;
import backend.academy.linktracker.scrapper.dto.StackoverflowQuestionsResponse;
import backend.academy.linktracker.scrapper.links.LinkCheckResult;
import backend.academy.linktracker.scrapper.links.LinkUpdateEntry;
import backend.academy.linktracker.scrapper.links.UpdateType;
import backend.academy.linktracker.scrapper.properties.StackoverflowProperties;
import backend.academy.linktracker.scrapper.service.LinkMessageFormatter;
import java.net.URI;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.HttpClientErrorException;

@Component
@RequiredArgsConstructor
public class StackoverflowLinkClient implements LinkClient {

    private static final Pattern QUESTION_PATTERN =
            Pattern.compile("^https?://(www\\.)?stackoverflow\\.com/questions/\\d+(/.*)?$", Pattern.CASE_INSENSITIVE);
    private static final String STACKOVERFLOW_SITE = "stackoverflow";
    private static final String SORT_ORDER_DESC = "desc";
    private static final String SORT_BY_CREATION = "creation";
    private static final String WITH_BODY_FILTER = "withbody";
    private static final String QUESTIONS_PATH_SEGMENT = "questions";
    private static final String UNKNOWN_AUTHOR = "unknown";
    private static final int PREVIEW_MAX_LENGTH = 200;

    private final StackoverflowHttpClient stackoverflowHttpClient;
    private final StackoverflowProperties stackoverflowProperties;
    private final LinkMessageFormatter formatter;

    @Override
    public boolean supports(URI url) {
        return QUESTION_PATTERN.matcher(url.toString()).matches();
    }

    @Override
    public Instant getLastUpdatedAt(URI uri) {
        long questionId = extractQuestionId(uri);

        StackoverflowQuestionsResponse response;
        try {
            response = stackoverflowHttpClient.getQuestion(
                    questionId,
                    STACKOVERFLOW_SITE,
                    nullIfBlank(stackoverflowProperties.getKey()),
                    nullIfBlank(stackoverflowProperties.getAccessToken()));
        } catch (HttpClientErrorException.NotFound e) {
            throw new IllegalArgumentException("StackOverflow question not found: " + uri, e);
        } catch (HttpClientErrorException e) {
            throw new IllegalArgumentException(
                    "Failed to access StackOverflow question: " + uri + " (" + e.getStatusCode() + ")", e);
        }

        if (response == null || response.items() == null || response.items().isEmpty()) {
            throw new IllegalArgumentException("Question not found: " + uri);
        }

        StackoverflowQuestionItem item = response.items().get(0);
        if (item.lastActivityDate() != null) {
            return Instant.ofEpochSecond(item.lastActivityDate());
        }
        if (item.lastEditDate() != null) {
            return Instant.ofEpochSecond(item.lastEditDate());
        }
        throw new IllegalArgumentException("StackOverflow question has no update time: " + uri);
    }

    @Override
    public LinkCheckResult checkForUpdates(URI url, Instant since) {
        long questionId = extractQuestionId(url);
        String key = nullIfBlank(stackoverflowProperties.getKey());
        String accessToken = nullIfBlank(stackoverflowProperties.getAccessToken());

        String questionTitle = fetchQuestionTitle(questionId, key, accessToken);

        StackoverflowAnswersResponse answers = stackoverflowHttpClient.getAnswers(
                questionId,
                STACKOVERFLOW_SITE,
                since.getEpochSecond(),
                SORT_ORDER_DESC,
                SORT_BY_CREATION,
                WITH_BODY_FILTER,
                key,
                accessToken);

        StackoverflowCommentsResponse comments = stackoverflowHttpClient.getComments(
                questionId,
                STACKOVERFLOW_SITE,
                since.getEpochSecond(),
                SORT_ORDER_DESC,
                SORT_BY_CREATION,
                WITH_BODY_FILTER,
                key,
                accessToken);

        List<LinkUpdateEntry> entries = new ArrayList<>();
        Instant maxTime = since;

        if (answers != null && answers.items() != null) {
            for (StackoverflowAnswerItem answer : answers.items()) {
                Instant createdAt = Instant.ofEpochSecond(answer.creationDate());
                String preview = formatter.crop(answer.body(), PREVIEW_MAX_LENGTH);
                String author = answer.owner() != null ? answer.owner().displayName() : UNKNOWN_AUTHOR;
                entries.add(new LinkUpdateEntry(UpdateType.NEW_ANSWER, questionTitle, author, createdAt, preview));
                if (createdAt.isAfter(maxTime)) {
                    maxTime = createdAt;
                }
            }
        }

        if (comments != null && comments.items() != null) {
            for (StackoverflowCommentItem comment : comments.items()) {
                Instant createdAt = Instant.ofEpochSecond(comment.creationDate());
                String preview = formatter.crop(comment.body(), PREVIEW_MAX_LENGTH);
                String author = comment.owner() != null ? comment.owner().displayName() : UNKNOWN_AUTHOR;
                entries.add(new LinkUpdateEntry(UpdateType.NEW_COMMENT, questionTitle, author, createdAt, preview));
                if (createdAt.isAfter(maxTime)) {
                    maxTime = createdAt;
                }
            }
        }

        if (entries.isEmpty()) {
            return LinkCheckResult.noUpdates();
        }

        return LinkCheckResult.withUpdates(maxTime.plusSeconds(1), entries);
    }

    private String fetchQuestionTitle(long questionId, String key, String accessToken) {
        StackoverflowQuestionsResponse questionResponse;
        try {
            questionResponse = stackoverflowHttpClient.getQuestion(questionId, STACKOVERFLOW_SITE, key, accessToken);
        } catch (HttpClientErrorException e) {
            throw new IllegalArgumentException(
                    "Failed to fetch StackOverflow question " + questionId + " (" + e.getStatusCode() + ")", e);
        }
        if (questionResponse == null
                || questionResponse.items() == null
                || questionResponse.items().isEmpty()
                || questionResponse.items().get(0).title() == null) {
            throw new IllegalArgumentException("StackOverflow question title not found for id: " + questionId);
        }
        return questionResponse.items().get(0).title();
    }

    private long extractQuestionId(URI uri) {
        List<String> parts = pathParts(uri);
        int questionsIndex = parts.indexOf(QUESTIONS_PATH_SEGMENT);
        return Long.parseLong(parts.get(questionsIndex + 1));
    }

    private static List<String> pathParts(URI uri) {
        return Arrays.stream(uri.getPath().split("/")).filter(s -> !s.isBlank()).toList();
    }

    private String nullIfBlank(String value) {
        return StringUtils.hasText(value) ? value : null;
    }
}
