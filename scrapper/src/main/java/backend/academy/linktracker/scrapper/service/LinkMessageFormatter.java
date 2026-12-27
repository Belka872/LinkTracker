package backend.academy.linktracker.scrapper.service;

import backend.academy.linktracker.scrapper.links.LinkUpdateEntry;
import java.net.URI;
import java.text.MessageFormat;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

@Component
public class LinkMessageFormatter {

    private static final int PREVIEW_MAX_LENGTH = 200;
    private static final DateTimeFormatter TIME_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneOffset.UTC);
    private static final String UNKNOWN_CREATED_TIME = "неизвестно";

    public String format(URI url, LinkUpdateEntry entry) {
        return switch (entry.type()) {
            case NEW_ISSUE -> formatIssue(url, entry);
            case NEW_PR -> formatPr(url, entry);
            case NEW_ANSWER -> formatAnswer(url, entry);
            case NEW_COMMENT -> formatComment(url, entry);
        };
    }

    public String formatProcessingFailure(URI url, Exception exception) {
        return MessageFormat.format("""
                Не удалось обработать ссылку: {0}
                Мы попробуем проверить ее снова позже.""", url);
    }

    public String crop(String text, int maxLength) {
        if (text == null) {
            return StringUtils.EMPTY;
        }
        String stripped = stripHtml(text).strip();
        if (stripped.length() <= maxLength) {
            return stripped;
        }
        return stripped.substring(0, maxLength) + "...";
    }

    public String stripHtml(String html) {
        if (html == null) {
            return StringUtils.EMPTY;
        }
        return html.replaceAll("<[^>]+>", "");
    }

    private String formatIssue(URI url, LinkUpdateEntry entry) {
        return MessageFormat.format(
                """
                Новый Issue в {0}
                Название: {1}
                Автор: {2}
                Время: {3}
                Превью: {4}""", url, entry.title(), entry.author(), formatTime(entry), crop(entry.preview(), PREVIEW_MAX_LENGTH));
    }

    private String formatPr(URI url, LinkUpdateEntry entry) {
        return MessageFormat.format(
                """
                Новый Pull Request в {0}
                Название: {1}
                Автор: {2}
                Время: {3}
                Превью: {4}""", url, entry.title(), entry.author(), formatTime(entry), crop(entry.preview(), PREVIEW_MAX_LENGTH));
    }

    private String formatAnswer(URI url, LinkUpdateEntry entry) {
        return MessageFormat.format(
                """
                Новый ответ на вопрос: {0}
                {1}
                Автор: {2}
                Время: {3}
                Превью: {4}""", entry.title(), url, entry.author(), formatTime(entry), crop(entry.preview(), PREVIEW_MAX_LENGTH));
    }

    private String formatComment(URI url, LinkUpdateEntry entry) {
        return MessageFormat.format(
                """
                Новый комментарий к вопросу: {0}
                {1}
                Автор: {2}
                Время: {3}
                Превью: {4}""", entry.title(), url, entry.author(), formatTime(entry), crop(entry.preview(), PREVIEW_MAX_LENGTH));
    }

    private String formatTime(LinkUpdateEntry entry) {
        if (entry.createdAt() == null) {
            return UNKNOWN_CREATED_TIME;
        }
        return TIME_FORMAT.format(entry.createdAt());
    }
}
