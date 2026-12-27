package backend.academy.linktracker.scrapper;

import static org.assertj.core.api.Assertions.assertThat;

import backend.academy.linktracker.scrapper.links.LinkUpdateEntry;
import backend.academy.linktracker.scrapper.links.UpdateType;
import backend.academy.linktracker.scrapper.service.LinkMessageFormatter;
import java.net.URI;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class LinkMessageFormatterTest {

    private final LinkMessageFormatter formatter = new LinkMessageFormatter();

    @Test
    void shouldTruncateTextLongerThan200Characters() {
        String text = "A".repeat(300);
        String result = formatter.crop(text, 200);
        assertThat(result).hasSize(203); // 200 + "..."
        assertThat(result).endsWith("...");
    }

    @Test
    void shouldNotTruncateTextShorterThan200Characters() {
        String text = "Short text";
        String result = formatter.crop(text, 200);
        assertThat(result).isEqualTo("Short text");
    }

    @Test
    void shouldNotTruncateTextExactly200Characters() {
        String text = "A".repeat(200);
        String result = formatter.crop(text, 200);
        assertThat(result).hasSize(200);
        assertThat(result).doesNotEndWith("...");
    }

    @Test
    void shouldReturnEmptyStringForNull() {
        assertThat(formatter.crop(null, 200)).isEmpty();
    }

    @Test
    void shouldStripHtmlBeforeTruncating() {
        String html = "<p>" + "X".repeat(250) + "</p>";
        String result = formatter.crop(html, 200);
        assertThat(result).doesNotContain("<p>");
        assertThat(result).doesNotContain("</p>");
        assertThat(result).hasSize(203); // 200 + "..."
    }

    @Test
    void shouldStripNestedHtmlTags() {
        String html = "<div><p>Hello <b>world</b></p></div>";
        assertThat(formatter.stripHtml(html)).isEqualTo("Hello world");
    }

    @Test
    void shouldFormatNewIssue() {
        LinkUpdateEntry entry = new LinkUpdateEntry(
                UpdateType.NEW_ISSUE, "Bug fix", "octocat", Instant.parse("2024-06-15T10:30:00Z"), "Some description");
        String result = formatter.format(URI.create("https://github.com/owner/repo"), entry);

        assertThat(result).contains("Issue");
        assertThat(result).contains("Bug fix");
        assertThat(result).contains("octocat");
        assertThat(result).contains("2024-06-15");
        assertThat(result).contains("Some description");
    }

    @Test
    void shouldFormatNewPullRequest() {
        LinkUpdateEntry entry = new LinkUpdateEntry(
                UpdateType.NEW_PR, "Feature X", "dev", Instant.parse("2024-06-15T10:30:00Z"), "PR body");
        String result = formatter.format(URI.create("https://github.com/owner/repo"), entry);

        assertThat(result).contains("Pull Request");
        assertThat(result).contains("Feature X");
        assertThat(result).contains("dev");
    }

    @Test
    void shouldFormatNewAnswer() {
        LinkUpdateEntry entry = new LinkUpdateEntry(
                UpdateType.NEW_ANSWER,
                "How to sort in Java?",
                "user123",
                Instant.parse("2024-06-15T10:30:00Z"),
                "Use Collections.sort()");
        String result = formatter.format(URI.create("https://stackoverflow.com/questions/123"), entry);

        assertThat(result).contains("ответ");
        assertThat(result).contains("How to sort in Java?");
        assertThat(result).contains("user123");
        assertThat(result).contains("Use Collections.sort()");
    }

    @Test
    void shouldFormatNewComment() {
        LinkUpdateEntry entry = new LinkUpdateEntry(
                UpdateType.NEW_COMMENT,
                "How to sort in Java?",
                "user456",
                Instant.parse("2024-06-15T10:30:00Z"),
                "Please clarify");
        String result = formatter.format(URI.create("https://stackoverflow.com/questions/123"), entry);

        assertThat(result).contains("комментарий");
        assertThat(result).contains("user456");
        assertThat(result).contains("Please clarify");
    }

    @Test
    void shouldTruncatePreviewInsideFormat() {
        String longBody = "A".repeat(300);
        LinkUpdateEntry entry = new LinkUpdateEntry(
                UpdateType.NEW_ISSUE, "Title", "author", Instant.parse("2024-06-15T10:30:00Z"), longBody);
        String result = formatter.format(URI.create("https://github.com/owner/repo"), entry);

        assertThat(result).contains("A".repeat(200) + "...");
        assertThat(result).doesNotContain("A".repeat(201));
    }

    @Test
    void shouldFormatProcessingFailure() {
        String result = formatter.formatProcessingFailure(
                URI.create("https://github.com/owner/repo"), new IllegalStateException("External API failure"));

        assertThat(result).contains("Не удалось обработать ссылку");
        assertThat(result).contains("https://github.com/owner/repo");
        assertThat(result).contains("Мы попробуем проверить ее снова позже");
    }
}
